import SwiftUI

struct BibleView: View {
    @EnvironmentObject var settingsStore: SettingsStore
    @EnvironmentObject var bibleStore: BibleStore
    @State private var showPicker = false

    private var ink: InkPalette { settingsStore.ink }
    private var lang: BibleLangMode { settingsStore.settings.bibleLangMode }

    var body: some View {
        VStack(spacing: 0) {
            // Exact top bar: [Book Ch v]      [ENG | LUG]  [🔍]
            HStack(spacing: 8) {
                Button(action: { showPicker = true }) {
                    HStack(spacing: 6) {
                        Text("\(lang == .luganda ? bibleStore.activeBook.luganda : bibleStore.activeBook.english) \(bibleStore.activeChapter)")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundColor(ink.text)
                            .lineLimit(1)
                        Image(systemName: "chevron.down")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(ink.text)
                    }
                    .padding(.horizontal, 14)
                    .frame(height: 44)
                    .background(ink.surface2)
                    .clipShape(Capsule())
                }

                Spacer(minLength: 4)

                Button {
                    let all = BibleLangMode.allCases
                    let idx = all.firstIndex(of: lang) ?? 0
                    settingsStore.settings.bibleLangMode = all[(idx + 1) % all.count]
                } label: {
                    Text(lang.rawValue)
                        .font(.system(size: 13, weight: .bold))
                        .foregroundColor(ink.text)
                        .padding(.horizontal, 12)
                        .frame(height: 44)
                        .background(ink.surface)
                        .clipShape(Capsule())
                }

                Button(action: { showPicker = true }) {
                    Image(systemName: "magnifyingglass")
                        .font(.system(size: 17, weight: .medium))
                        .foregroundColor(ink.text)
                        .frame(width: 44, height: 44)
                        .background(ink.surface)
                        .clipShape(Circle())
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 10)

            ScrollView(showsIndicators: false) {
                VStack(alignment: .leading, spacing: 14) {
                    Text(bibleStore.activeBook.category)
                        .font(.system(size: 12, weight: .bold))
                        .foregroundColor(ink.accent)
                    Text(bibleStore.activeBook.english)
                        .font(.system(size: 34, weight: .bold))
                        .foregroundColor(ink.text)
                    Text("\(bibleStore.activeBook.luganda) · Chapter \(bibleStore.activeChapter)")
                        .font(.system(size: 14))
                        .foregroundColor(ink.muted)

                    if bibleStore.isLoading {
                        ProgressView().tint(ink.accent).padding(.vertical, 32)
                    } else if let err = bibleStore.errorText {
                        Text(err).font(.system(size: 14)).foregroundColor(ink.muted).padding(.vertical, 16)
                    } else {
                        ForEach(bibleStore.verses) { v in
                            HStack(alignment: .top, spacing: 10) {
                                Text("\(v.verse)")
                                    .font(.system(size: 12, weight: .bold))
                                    .foregroundColor(ink.accent)
                                    .frame(width: 24, alignment: .trailing)
                                    .padding(.top, 3)
                                Text(v.english)
                                    .font(.system(size: settingsStore.settings.bibleFontSize))
                                    .foregroundColor(ink.text)
                                    .lineSpacing(5)
                            }
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 6)
                .padding(.bottom, 100)
            }
        }
        .sheet(isPresented: $showPicker) {
            BookChapterPickerSheet(ink: ink, initialBook: bibleStore.activeBook) { book, ch in
                showPicker = false
                Task { await bibleStore.loadChapter(book: book, chapter: ch) }
            }
            .presentationDetents([.large])
            .presentationDragIndicator(.visible)
        }
    }
}

struct BookChapterPickerSheet: View {
    let ink: InkPalette
    @State var selectedBook: BibleBook?
    let onSelect: (BibleBook, Int) -> Void

    @State private var search = ""
    @State private var testament = 0

    init(ink: InkPalette, initialBook: BibleBook?, onSelect: @escaping (BibleBook, Int) -> Void) {
        self.ink = ink
        self._selectedBook = State(initialValue: initialBook)
        self.onSelect = onSelect
    }

    var body: some View {
        ZStack {
            sheetBackground(ink: ink)
            VStack(spacing: 12) {
                // Header
                HStack {
                    if selectedBook != nil {
                        Button(action: { selectedBook = nil }) {
                            Image(systemName: "chevron.left")
                                .font(.system(size: 17, weight: .semibold))
                                .foregroundColor(ink.text)
                                .frame(width: 40, height: 40)
                                .background(ink.surface2)
                                .clipShape(Circle())
                        }
                    }
                    Spacer()
                    VStack(spacing: 1) {
                        Text(selectedBook?.english ?? "Select Book")
                            .font(.system(size: 18, weight: .bold))
                            .foregroundColor(ink.text)
                        if let lug = selectedBook?.luganda {
                            Text(lug).font(.system(size: 13)).foregroundColor(ink.muted)
                        }
                    }
                    Spacer()
                    if selectedBook != nil {
                        Color.clear.frame(width: 40, height: 40)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 16)

                if let book = selectedBook {
                    HStack {
                        Text("\(book.chapters) chapters").font(.system(size: 14.5)).foregroundColor(ink.muted)
                        Spacer()
                        Button(action: { selectedBook = nil }) {
                            HStack(spacing: 4) {
                                Image(systemName: "chevron.left")
                                Text("Browse All 66 Books")
                            }
                            .font(.system(size: 14.5, weight: .semibold))
                            .foregroundColor(ink.text)
                        }
                    }
                    .padding(.horizontal, 16)

                    ScrollView {
                        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 5), spacing: 8) {
                            ForEach(1...book.chapters, id: \.self) { ch in
                                Button(action: { onSelect(book, ch) }) {
                                    Text("\(ch)")
                                        .font(.system(size: 15, weight: .semibold))
                                        .foregroundColor(ink.text)
                                        .frame(maxWidth: .infinity)
                                        .frame(height: 44)
                                        .background(ink.surface2)
                                        .clipShape(Capsule())
                                }
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.bottom, 24)
                    }
                } else {
                    TextField("Filter books...", text: $search)
                        .padding(.horizontal, 14)
                        .frame(height: 42)
                        .background(ink.surface2)
                        .foregroundColor(ink.text)
                        .clipShape(Capsule())
                        .padding(.horizontal, 16)

                    if search.trimmingCharacters(in: .whitespaces).isEmpty {
                        HStack {
                            testamentBtn("Old Testament (39)", idx: 0)
                            Rectangle().fill(ink.accent.opacity(0.6)).frame(width: 1, height: 18)
                            testamentBtn("New Testament (27)", idx: 1)
                        }
                        .padding(.horizontal, 16)
                    }

                    let q = search.trimmingCharacters(in: .whitespaces).lowercased()
                    let list = BibleStore.books.filter { b in
                        let tOk = !q.isEmpty || (testament == 0 ? b.oldTestament : !b.oldTestament)
                        let qOk = q.isEmpty || b.english.lowercased().contains(q) || b.luganda.lowercased().contains(q)
                        return tOk && qOk
                    }

                    ScrollView {
                        LazyVGrid(columns: [GridItem(.flexible(), spacing: 8), GridItem(.flexible(), spacing: 8)], spacing: 8) {
                            ForEach(list) { b in
                                Button(action: { selectedBook = b }) {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(b.english)
                                            .font(.system(size: 14.5, weight: .semibold))
                                            .foregroundColor(ink.text)
                                            .lineLimit(1)
                                        Text("\(b.luganda) · \(b.chapters) ch")
                                            .font(.system(size: 11.5))
                                            .foregroundColor(ink.muted)
                                            .lineLimit(1)
                                    }
                                    .padding(12)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .background(ink.surface2)
                                    .clipShape(RoundedRectangle(cornerRadius: 10))
                                }
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.bottom, 24)
                    }
                }
            }
        }
    }

    private func testamentBtn(_ label: String, idx: Int) -> some View {
        Button(action: { testament = idx }) {
            Text(testament == idx ? "• \(label)" : label)
                .font(.system(size: 13.5, weight: testament == idx ? .bold : .medium))
                .foregroundColor(ink.text)
                .frame(maxWidth: .infinity)
        }
    }
}
