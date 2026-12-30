/**
 * Jehovah Ezer — Cloudflare Worker API (R2 + D1)
 * Zero-egress media storage with a hard 9.5 GB free-tier safety cap.
 *
 * Secret required for uploads/deletes:
 *   wrangler secret put UPLOAD_TOKEN
 *
 * Routes:
 *   GET    /health           -> storage usage, cap status, warning flag
 *   GET    /messages         -> JSON list of cloud messages (newest first)
 *   POST   /upload           -> multipart upload (Bearer UPLOAD_TOKEN required)
 *   GET    /media/:key       -> R2 streaming with HTTP Range seeking support
 *   PATCH  /messages/:id     -> update title, description, speaker in D1 (Bearer UPLOAD_TOKEN)
 *   DELETE /messages/:id     -> remove R2 object + D1 row (Bearer UPLOAD_TOKEN)
 */

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, PATCH, DELETE, OPTIONS",
  "Access-Control-Allow-Headers": "Authorization, Content-Type, Range",
  "Access-Control-Expose-Headers": "Accept-Ranges, Content-Length, Content-Range",
};

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...CORS_HEADERS,
    },
  });
}

function isAuthorized(request, env) {
  if (!env.UPLOAD_TOKEN) return false;
  const auth = request.headers.get("Authorization") || "";
  return auth === `Bearer ${env.UPLOAD_TOKEN}`;
}

async function getUsage(env) {
  const row = await env.DB.prepare(
    "SELECT COALESCE(SUM(size_bytes), 0) AS used_bytes, COUNT(*) AS file_count FROM messages"
  ).first();
  const usedBytes = Number(row?.used_bytes || 0);
  const fileCount = Number(row?.file_count || 0);
  const maxBytes = Number(env.MAX_BYTES || 10200547328); // 9.5 GB
  const warnPercent = Number(env.WARN_PERCENT || 80);
  const percentUsed = maxBytes > 0 ? Math.min(100, Number(((usedBytes / maxBytes) * 100).toFixed(1))) : 0;
  return {
    usedBytes,
    maxBytes,
    remainingBytes: Math.max(0, maxBytes - usedBytes),
    percentUsed,
    fileCount,
    nearCap: percentUsed >= warnPercent,
    atCap: usedBytes >= maxBytes,
  };
}

function sanitizeKeySegment(name) {
  return String(name || "file")
    .toLowerCase()
    .replace(/[^a-z0-9._-]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 64) || "file";
}

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    const url = new URL(request.url);
    const path = url.pathname;

    try {
      // 1. Storage health & cap status (public read so apps can show the usage bar)
      if (path === "/health" && request.method === "GET") {
        const usage = await getUsage(env);
        return json({ ok: true, ...usage });
      }

      // 2. List messages (public read)
      if (path === "/messages" && request.method === "GET") {
        const { results } = await env.DB.prepare(
          "SELECT * FROM messages ORDER BY created_at DESC LIMIT 200"
        ).all();
        const origin = url.origin;
        const items = (results || []).map((row) => ({
          id: row.id,
          title: row.title,
          speaker: row.speaker,
          date: row.date,
          duration: row.duration,
          description: row.description,
          kind: row.kind,
          mediaKey: row.media_key,
          mediaUrl: `${origin}/media/${encodeURIComponent(row.media_key)}`,
          mimeType: row.mime_type,
          sizeBytes: Number(row.size_bytes || 0),
          audience: row.audience || "All",
          isSeries: Boolean(row.is_series),
          seriesName: row.series_name || "",
          createdAt: Number(row.created_at || 0),
        }));
        const usage = await getUsage(env);
        return json({ ok: true, items, usage });
      }

      // 3. Stream media from R2 with full HTTP Range support for smooth seeking
      if (path.startsWith("/media/") && (request.method === "GET" || request.method === "HEAD")) {
        const key = decodeURIComponent(path.slice("/media/".length));
        if (!key) return json({ error: "Missing media key" }, 400);

        const rangeHeader = request.headers.get("Range");
        const options = rangeHeader ? { range: request.headers } : undefined;
        const obj = await env.MEDIA_BUCKET.get(key, options);
        if (!obj) return json({ error: "File not found" }, 404);

        const headers = new Headers(CORS_HEADERS);
        obj.writeHttpMetadata(headers);
        headers.set("Accept-Ranges", "bytes");
        headers.set("ETag", obj.httpEtag);
        headers.set("Cache-Control", "public, max-age=86400");

        if (rangeHeader && obj.range) {
          const offset = obj.range.offset ?? 0;
          const length = obj.range.length ?? obj.size - offset;
          const end = offset + length - 1;
          headers.set("Content-Range", `bytes ${offset}-${end}/${obj.size}`);
          headers.set("Content-Length", String(length));
          return new Response(request.method === "HEAD" ? null : obj.body, {
            status: 206,
            headers,
          });
        }

        headers.set("Content-Length", String(obj.size));
        return new Response(request.method === "HEAD" ? null : obj.body, {
          status: 200,
          headers,
        });
      }

      // 4. Upload a file to R2 + record metadata in D1 (enforces hard 9.5 GB cap)
      if (path === "/upload" && request.method === "POST") {
        if (!isAuthorized(request, env)) {
          return json({ error: "Unauthorized — set a valid Admin Upload Token in Settings." }, 401);
        }

        const form = await request.formData();
        const file = form.get("file");
        if (!file || typeof file === "string") {
          return json({ error: "Missing 'file' field in multipart upload." }, 400);
        }

        const maxFileBytes = Number(env.MAX_FILE_BYTES || 524288000);
        const fileSize = Number(file.size || 0);
        if (fileSize <= 0) {
          return json({ error: "Uploaded file is empty." }, 400);
        }
        if (fileSize > maxFileBytes) {
          const maxMb = Math.round(maxFileBytes / (1024 * 1024));
          return json({ error: `File is too large (max ${maxMb} MB per upload).` }, 413);
        }

        // HARD FREE-TIER SAFETY CAP CHECK
        const usage = await getUsage(env);
        if (usage.usedBytes + fileSize > usage.maxBytes) {
          const usedGb = (usage.usedBytes / 1024 ** 3).toFixed(2);
          const capGb = (usage.maxBytes / 1024 ** 3).toFixed(1);
          return json(
            {
              error: `Cloud storage safety cap reached (${usedGb} / ${capGb} GB). Delete old files to stay free.`,
              code: "CAP_REACHED",
              usage,
            },
            413
          );
        }

        const id = String(form.get("id") || `cf_${crypto.randomUUID().slice(0, 8)}`);
        const title = String(form.get("title") || file.name || "Untitled").trim();
        const speaker = String(form.get("speaker") || "Jehovah Ezer").trim();
        const date = String(form.get("date") || new Date().toLocaleDateString("en-US", { month: "short", day: "numeric", year: "numeric" }));
        const kind = String(form.get("kind") || "Video").trim();
        const duration = String(form.get("duration") || kind).trim();
        const description = String(form.get("description") || "").trim();
        const audience = String(form.get("audience") || "All").trim() || "All";
        const isSeries = String(form.get("isSeries") || "false") === "true" ? 1 : 0;
        const seriesName = isSeries ? String(form.get("seriesName") || "").trim() : "";
        const mimeType = file.type || "application/octet-stream";

        const origName = file.name || `${id}.bin`;
        const ext = origName.includes(".") ? sanitizeKeySegment(origName.split(".").pop()) : "bin";
        const mediaKey = `${sanitizeKeySegment(kind)}/${id}.${ext}`;

        await env.MEDIA_BUCKET.put(mediaKey, file.stream(), {
          httpMetadata: { contentType: mimeType },
        });

        const now = Date.now();
        await env.DB.prepare(
          `INSERT INTO messages
            (id, title, speaker, date, duration, description, kind, media_key, mime_type, size_bytes, audience, is_series, series_name, created_at)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
        )
          .bind(
            id,
            title,
            speaker,
            date,
            duration,
            description,
            kind,
            mediaKey,
            mimeType,
            fileSize,
            audience,
            isSeries,
            seriesName,
            now
          )
          .run();

        const updatedUsage = await getUsage(env);
        return json(
          {
            ok: true,
            item: {
              id,
              title,
              speaker,
              date,
              duration,
              description,
              kind,
              mediaKey,
              mediaUrl: `${url.origin}/media/${encodeURIComponent(mediaKey)}`,
              mimeType,
              sizeBytes: fileSize,
              audience,
              isSeries: Boolean(isSeries),
              seriesName,
              createdAt: now,
            },
            usage: updatedUsage,
          },
          201
        );
      }

      // 5. Update cloud message metadata (title, description, speaker)
      if (path.startsWith("/messages/") && request.method === "PATCH") {
        if (!isAuthorized(request, env)) {
          return json({ error: "Unauthorized — set a valid Admin Upload Token in Settings." }, 401);
        }
        const id = decodeURIComponent(path.slice("/messages/".length));
        const body = await request.json().catch(() => ({}));
        const existing = await env.DB.prepare("SELECT id, title, description, speaker FROM messages WHERE id = ?").bind(id).first();
        if (!existing) return json({ error: "Message not found" }, 404);
        const nextTitle = typeof body.title === "string" && body.title.trim() ? body.title.trim() : existing.title;
        const nextDesc = typeof body.description === "string" ? body.description.trim() : existing.description;
        const nextSpeaker = typeof body.speaker === "string" && body.speaker.trim() ? body.speaker.trim() : existing.speaker;
        await env.DB.prepare("UPDATE messages SET title = ?, description = ?, speaker = ? WHERE id = ?")
          .bind(nextTitle, nextDesc, nextSpeaker, id)
          .run();
        return json({ ok: true, id, title: nextTitle, description: nextDesc, speaker: nextSpeaker });
      }

      // 6. Delete a cloud message (frees R2 storage immediately)
      if (path.startsWith("/messages/") && request.method === "DELETE") {
        if (!isAuthorized(request, env)) {
          return json({ error: "Unauthorized — set a valid Admin Upload Token in Settings." }, 401);
        }
        const id = decodeURIComponent(path.slice("/messages/".length));
        const row = await env.DB.prepare("SELECT media_key FROM messages WHERE id = ?").bind(id).first();
        if (!row) return json({ error: "Message not found" }, 404);

        await env.MEDIA_BUCKET.delete(row.media_key);
        await env.DB.prepare("DELETE FROM messages WHERE id = ?").bind(id).run();
        const usage = await getUsage(env);
        return json({ ok: true, deletedId: id, usage });
      }

      return json({ error: "Not found" }, 404);
    } catch (err) {
      return json({ error: err?.message || "Internal server error" }, 500);
    }
  },
};
