package com.fellowship.app.model

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.ui.components.BottomSheet
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.theme.Ink
import com.fellowship.app.ui.theme.Type
import com.fellowship.app.ui.theme.grain
import kotlinx.coroutines.delay
import java.security.MessageDigest

/**
 * WatchHub-style PIN + recovery password lock protecting admin actions in Fellowship
 * (uploading via the + button, adding devotions, and deleting content).
 */
object AdminLock {
    private const val PREFS = "fellowship_admin_lock"
    private const val KEY_PIN = "admin_pin_code"
    private const val KEY_PRIMARY_PASS_DIGEST = "admin_primary_pass_digest"
    private const val KEY_PASS_DIGEST = "admin_pass_digest"
    private const val KEY_INIT_DEFAULT = "admin_default_lock_initialized"
    private const val KEY_TIMEOUT = "admin_lock_timeout"
    // Salted SHA-256 digest of the pre-configured admin lock password
    private const val DEFAULT_PRIMARY_DIGEST = "5bda89ec624b1423fff97ebd64181f93d60febbf91466e86720a313c016b57c1"

    const val IMMEDIATELY = 0L
    const val UNTIL_CLOSED = -1L

    val TIMEOUTS = listOf(
        IMMEDIATELY to "Now",
        60_000L to "1 min",
        300_000L to "5 min",
        900_000L to "15 min",
        1_800_000L to "30 min",
        UNTIL_CLOSED to "Close"
    )

    private var prefs: SharedPreferences? = null

    var unlocked by mutableStateOf(false)
        private set

    private var unlockedAt = 0L
    private var backgroundedAt = 0L

    var asking by mutableStateOf(false)
        private set

    var asks by mutableIntStateOf(0)
        private set

    var askingReason by mutableStateOf("Admin password or PIN required")
        private set

    var timeout by mutableLongStateOf(300_000L)
        private set

    private var pendingAction: (() -> Unit)? = null

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        timeout = p.getLong(KEY_TIMEOUT, 300_000L)
        if (!p.getBoolean(KEY_INIT_DEFAULT, false)) {
            p.edit()
                .putString(KEY_PRIMARY_PASS_DIGEST, DEFAULT_PRIMARY_DIGEST)
                .putBoolean(KEY_INIT_DEFAULT, true)
                .apply()
        }
    }

    private fun digest(text: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(("fellowship:" + text).toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun code(): String? = prefs?.getString(KEY_PIN, null)?.takeIf { it.length == 4 }

    fun hasPrimaryPassword(): Boolean = prefs?.getString(KEY_PRIMARY_PASS_DIGEST, null) != null

    fun isEnabled(): Boolean = code() != null || hasPrimaryPassword()

    fun setPin(newPin: String?) {
        val clean = newPin?.takeIf { it.length == 4 && it.all(Char::isDigit) }
        prefs?.edit()?.apply {
            if (clean == null) remove(KEY_PIN) else putString(KEY_PIN, clean)
        }?.apply()
        if (clean == null) {
            prefs?.edit()?.remove(KEY_PRIMARY_PASS_DIGEST)?.apply()
            unlocked = false
            asking = false
            pendingAction = null
        } else {
            unlocked = true
            unlockedAt = System.currentTimeMillis()
        }
    }

    fun hasPassword(): Boolean = prefs?.getString(KEY_PASS_DIGEST, null) != null

    fun setPassword(password: String?) {
        val clean = password?.trim()?.takeIf { it.length >= 4 }
        prefs?.edit()?.apply {
            if (clean == null) remove(KEY_PASS_DIGEST) else putString(KEY_PASS_DIGEST, digest(clean))
        }?.apply()
    }

    fun chooseTimeout(ms: Long) {
        timeout = ms
        prefs?.edit()?.putLong(KEY_TIMEOUT, ms)?.apply()
    }

    private fun isOpen(): Boolean =
        unlocked && (timeout == UNTIL_CLOSED || (timeout > 0L && System.currentTimeMillis() - unlockedAt < timeout))

    fun needed(): Boolean = isEnabled() && !isOpen()

    fun relock() {
        unlocked = false
        unlockedAt = 0L
        backgroundedAt = 0L
        asking = false
        pendingAction = null
    }

    fun backgrounded() {
        backgroundedAt = System.currentTimeMillis()
        if (timeout == IMMEDIATELY) {
            unlocked = false
        }
        asking = false
        pendingAction = null
    }

    /**
     * Checks both App Lock (time spent in background) and sheet access timeout
     * using the single shared admin timeout setting.
     */
    fun onResumed() {
        if (!unlocked) return
        val now = System.currentTimeMillis()
        if (timeout == IMMEDIATELY) {
            unlocked = false
        } else if (timeout > 0L) {
            val awayMs = if (backgroundedAt > 0L) now - backgroundedAt else 0L
            val sinceUnlockMs = now - unlockedAt
            if (awayMs >= timeout || sinceUnlockMs >= timeout) {
                unlocked = false
            }
        }
        backgroundedAt = 0L
    }

    fun dismiss() {
        asking = false
        pendingAction = null
    }

    fun requireAdmin(reason: String = "Enter admin PIN to continue", onAuthorized: () -> Unit) {
        if (!needed()) {
            onAuthorized()
            return
        }
        askingReason = reason
        pendingAction = onAuthorized
        asking = true
        asks++
    }

    private fun markUnlocked() {
        unlocked = true
        unlockedAt = System.currentTimeMillis()
    }

    fun tryCode(typed: String): Boolean {
        val ok = typed == code()
        if (ok) markUnlocked()
        return ok
    }

    fun tryPassword(typed: String): Boolean {
        val d = digest(typed.trim())
        val primary = prefs?.getString(KEY_PRIMARY_PASS_DIGEST, null)
        val backup = prefs?.getString(KEY_PASS_DIGEST, null)
        val ok = (primary != null && d == primary) || (backup != null && d == backup)
        if (ok) markUnlocked()
        return ok
    }

    fun completePending() {
        val action = pendingAction
        asking = false
        pendingAction = null
        action?.invoke()
    }
}

/**
 * WatchHub-style Admin Lock sheet with auto-focused 4-digit PIN pad, green blinking cursor,
 * instant verification on the 4th digit, and optional recovery password fallback.
 */
@Composable
fun AdminLockSheet() {
    if (!AdminLock.asking) return
    val context = LocalContext.current
    var typed by remember(AdminLock.asks) { mutableStateOf("") }
    var byPassword by remember(AdminLock.asks) { mutableStateOf(AdminLock.code() == null) }
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(byPassword, AdminLock.asks) {
        focused = false
        var tries = 0
        while (!focused && tries < 25) {
            delay(80)
            runCatching { focus.requestFocus() }
            runCatching { keyboard?.show() }
            tries++
        }
        runCatching { keyboard?.show() }
    }

    BottomSheet(
        title = "Admin Lock",
        onDismiss = { AdminLock.dismiss() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = AdminLock.askingReason,
                style = Type.meta.copy(color = Ink.muted),
                textAlign = TextAlign.Center
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Ink.surface2).grain()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Lc(icon = L.drawable.lucide_ic_lock, tint = Ink.muted, size = 22.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (typed.isEmpty()) {
                        Text(
                            text = if (byPassword) "Auth Password" else "Auth Pin",
                            style = Type.label.copy(color = Ink.faint),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                    if (byPassword) {
                        BasicTextField(
                            value = typed,
                            onValueChange = { typed = it.replace("\n", "") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focus)
                                .onFocusChanged { focused = it.isFocused },
                            textStyle = TextStyle(color = Ink.text, fontSize = 16.sp, textAlign = TextAlign.Center),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = {
                                if (AdminLock.tryPassword(typed)) {
                                    AdminLock.completePending()
                                } else {
                                    typed = ""
                                    Toast.makeText(context, "Wrong password", Toast.LENGTH_SHORT).show()
                                }
                            }),
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            cursorBrush = SolidColor(Ink.download)
                        )
                    } else {
                        BasicTextField(
                            value = typed,
                            onValueChange = { v ->
                                typed = v.filter(Char::isDigit).take(4)
                                if (typed.length == 4) {
                                    if (AdminLock.tryCode(typed)) {
                                        AdminLock.completePending()
                                    } else {
                                        typed = ""
                                        Toast.makeText(context, "Wrong PIN", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focus)
                                .onFocusChanged { focused = it.isFocused },
                            textStyle = TextStyle(
                                color = Ink.text,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 16.sp,
                                textAlign = TextAlign.Center
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword,
                                imeAction = ImeAction.Done
                            ),
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            cursorBrush = SolidColor(Ink.download)
                        )
                    }
                }
                Spacer(Modifier.width(22.dp))
            }

            if (byPassword) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Ink.monoSelectedBg)
                        .clickable {
                            if (AdminLock.tryPassword(typed)) {
                                AdminLock.completePending()
                            } else {
                                typed = ""
                                Toast.makeText(context, "Wrong password", Toast.LENGTH_SHORT).show()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Unlock",
                        style = Type.label.copy(color = Ink.monoSelectedFg, fontWeight = FontWeight.Bold)
                    )
                }
            }

            if (AdminLock.code() != null && AdminLock.hasPassword()) {
                Text(
                    text = if (byPassword) "Use 4-digit PIN instead" else "Forgot PIN? Use password",
                    style = Type.meta.copy(color = Ink.accent, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            byPassword = !byPassword
                            typed = ""
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
