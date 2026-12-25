import SwiftUI

struct PrepView: View {
    @EnvironmentObject var settingsStore: SettingsStore
    @EnvironmentObject var prepStore: PrepStore
    let onBack: () -> Void

    @State private var activeNoteId: String? = nil
    @State private var search = ""
    @State private var category = "All"
    @State private var shareURL: URL? = nil
    @State private var showExportFor: PrepNote? = nil

    private var ink: InkPalette { settingsStore.ink }

    var body: some View {
        ZStack {
            ink.bg.ignoresSafeArea()
            if let noteId = activeNoteId, let idx = prepStore.notes.firstIndex(where: { $0.id == noteId }) {
                PrepEditorView(
                    ink: ink,
                    note: prepStore.notes[idx],
                    onBack: { activeNoteId = nil },
                    onChange: { prepStore.upsert($0) },
                    onDelete: {
                        prepStore.delete(id: noteId)
                        activeNoteId = nil
                    },
                    onExport: { showExportFor = $0 }
                )
            } else {
                VStack(spacing: 12) {
                    HStack(spacing: 10) {
                        Button(action: onBack) {
                            Image(systemName: "chevron.left")
                                .font(.system(size: 17, weight: .semibold))
                                .foregroundColor(ink.text)
                                .frame(width: 40, height: 40)
                                .background(ink.surface2)
                                .clipShape(Circle())
                        }
                        Text("Prep")
                            .font(.system(size: 26, weight: .bold))
                            .foregroundColor(ink.text)
                        Spacer()
                        Button {
                            let created = PrepNote(category: category == "All" ? "Sermon" : category)
                            prepStore.upsert(created)
                            activeNoteId = created.id
                        } label: {
                            Image(systemName: "plus")
                                .font(.system(size: 18, weight: .bold))
                                .foregroundColor(ink.onAccent)
                                .frame(width: 40, height: 40)
                                .background(ink.accent)
                                .clipShape(Circle())
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 10)

                    TextField("Search sermons, scriptures, notes...", text: $search)
                        .padding(.horizontal, 14)
                        .frame(height: 42)
                        .background(ink.surface2)
                        .foregroundColor(ink.text)
                        .clipShape(Capsule())
                        .padding(.horizontal, 16)

                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(["All"] + PrepStore.categories, id: \.self) { cat in
                                Button(action: { category = cat }) {
                                    Text(cat)
                                        .font(.system(size: 12.5, weight: category == cat ? .bold : .medium))
                                        .foregroundColor(category == cat ? ink.monoSelectedFg : ink.text)
                                        .padding(.horizontal, 14)
                                        .frame(height: 32)
                                        .background(category == cat ? ink.monoSelectedBg : ink.surface2)
                                        .clipShape(Capsule())
                                }
                            }
                        }
                        .padding(.horizontal, 16)
                    }

                    let q = search.trimmingCharacters(in: .whitespaces).lowercased()
                    let list = prepStore.notes.filter { n in
                        (category == "All" || n.category == category) &&
                        (q.isEmpty || n.title.lowercased().contains(q) || n.scripture.lowercased().contains(q) || n.body.lowercased().contains(q))
                    }

                    ScrollView {
                        LazyVStack(spacing: 10) {
                            ForEach(list) { note in
                                Button(action: { activeNoteId = note.id }) {
                                    VStack(alignment: .leading, spacing: 5) {
                                        Text(note.title.isEmpty ? "Untitled Sermon Prep" : note.title)
                                            .font(.system(size: 16, weight: .bold))
                                            .foregroundColor(ink.text)
                                        if !note.scripture.isEmpty {
                                            Text(note.scripture)
                                                .font(.system(size: 12.5, weight: .semibold))
                                                .foregroundColor(ink.accent)
                                        }
                                        Text(note.body)
                                            .font(.system(size: 13))
                                            .foregroundColor(ink.muted)
                                            .lineLimit(2)
                                        Text("\(note.category) · \(PrepStore.wordCount(note.body))w (~\(PrepStore.estimateMinutes(note.body))m)")
                                            .font(.system(size: 11.5))
                                            .foregroundColor(ink.faint)
                                    }
                                    .padding(14)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .background(ink.surface)
                                    .clipShape(RoundedRectangle(cornerRadius: 12))
                                }
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.bottom, 24)
                    }
                }
            }
        }
        .sheet(item: $showExportFor) { target in
            ZStack {
                sheetBackground(ink: ink)
                VStack(alignment: .leading, spacing: 10) {
                    Text("Convert & Share")
                        .font(.system(size: 20, weight: .bold))
                        .foregroundColor(ink.text)
                    ForEach(PrepExportFormat.allCases) { fmt in
                        Button {
                            if let url = PrepStore.exportURL(for: target, format: fmt) {
                                showExportFor = nil
                                shareURL = url
                            }
                        } label: {
                            HStack(spacing: 12) {
                                Image(systemName: "doc.text.fill").foregroundColor(ink.accent)
                                Text(fmt.label).font(.system(size: 15, weight: .semibold)).foregroundColor(ink.text)
                                Spacer()
                            }
                            .padding(.vertical, 10)
                        }
                    }
                    Spacer()
                }
                .padding(20)
            }
            .presentationDetents([.medium])
            .presentationDragIndicator(.visible)
        }
        .sheet(isPresented: Binding(get: { shareURL != nil }, set: { if !$0 { shareURL = nil } })) {
            if let url = shareURL {
                ShareSheet(items: [url])
            }
        }
    }
}

private struct PrepEditorView: View {
    let ink: InkPalette
    @State var note: PrepNote
    let onBack: () -> Void
    let onChange: (PrepNote) -> Void
    let onDelete: () -> Void
    let onExport: (PrepNote) -> Void

    @State private var highlightInput = ""
    @State private var highlightColor = 0

    var body: some View {
        VStack(spacing: 10) {
            HStack(spacing: 8) {
                Button(action: onBack) {
                    Image(systemName: "chevron.left")
                        .foregroundColor(ink.text)
                        .frame(width: 40, height: 40)
                        .background(ink.surface2)
                        .clipShape(Circle())
                }
                Text("\(PrepStore.wordCount(note.body)) words · ~\(PrepStore.estimateMinutes(note.body)) min")
                    .font(.system(size: 12.5))
                    .foregroundColor(ink.muted)
                Spacer()
                Button(action: { onExport(note) }) {
                    Image(systemName: "square.and.arrow.up")
                        .foregroundColor(ink.text)
                        .frame(width: 40, height: 40)
                        .background(ink.surface2)
                        .clipShape(Circle())
                }
                Button(action: onDelete) {
                    Image(systemName: "trash")
                        .foregroundColor(ink.muted)
                        .frame(width: 40, height: 40)
                        .background(ink.surface2)
                        .clipShape(Circle())
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 10)

            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    TextField("Sermon title...", text: $note.title)
                        .font(.system(size: 22, weight: .bold))
                        .foregroundColor(ink.text)
                        .onChange(of: note.title) { _ in onChange(note) }

                    TextField("Scripture reference (e.g. Romans 8:28)", text: $note.scripture)
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(ink.accent)
                        .padding(10)
                        .background(ink.surface2)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                        .onChange(of: note.scripture) { _ in onChange(note) }

                    // Highlight quick add
                    HStack(spacing: 8) {
                        ForEach(0..<4, id: \.self) { i in
                            Circle()
                                .fill(Color(hex: PrepStore.highlightHexes[i]))
                                .frame(width: 24, height: 24)
                                .overlay(Circle().stroke(highlightColor == i ? ink.text : .clear, lineWidth: 2))
                                .onTapGesture { highlightColor = i }
                        }
                        TextField("Add highlight quote...", text: $highlightInput)
                            .font(.system(size: 13))
                            .foregroundColor(ink.text)
                            .padding(.horizontal, 10)
                            .frame(height: 32)
                            .background(ink.surface2)
                            .clipShape(Capsule())
                        Button("Add") {
                            let t = highlightInput.trimmingCharacters(in: .whitespacesAndNewlines)
                            if !t.isEmpty {
                                note.highlights.append(PrepHighlight(text: t, colorIndex: highlightColor))
                                highlightInput = ""
                                onChange(note)
                            }
                        }
                        .font(.system(size: 12.5, weight: .bold))
                        .foregroundColor(ink.accent)
                    }

                    ForEach(note.highlights) { h in
                        let col = Color(hex: PrepStore.highlightHexes[min(h.colorIndex, 3)])
                        HStack(spacing: 8) {
                            Rectangle().fill(col).frame(width: 3)
                            Text(h.text).font(.system(size: 13)).foregroundColor(ink.text)
                            Spacer()
                        }
                        .padding(8)
                        .background(col.opacity(0.16))
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                    }

                    TextEditor(text: $note.body)
                        .frame(minHeight: 340)
                        .scrollContentBackground(.hidden)
                        .font(.system(size: 15.5))
                        .foregroundColor(ink.text)
                        .onChange(of: note.body) { _ in onChange(note) }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 24)
            }
        }
    }
}
