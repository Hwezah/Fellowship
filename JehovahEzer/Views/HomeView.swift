import SwiftUI

struct HomeView: View {
    @EnvironmentObject var settingsStore: SettingsStore
    @EnvironmentObject var devotionStore: DevotionStore
    @Binding var showAddDevotion: Bool
    let onRequireAdmin: (@escaping () -> Void) -> Void

    @State private var showAbout = false
    private var ink: InkPalette { settingsStore.ink }
    private var latest: MessageItem { DemoContent.messages[0] }

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 18) {
                Button(action: { showAbout.toggle() }) {
                    HStack {
                        Text("Welcome")
                            .font(.system(size: 32, weight: .bold))
                            .foregroundColor(ink.text)
                        Spacer()
                        Image(systemName: showAbout ? "chevron.up" : "chevron.down")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundColor(ink.text)
                    }
                }

                if showAbout {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Jehovah Ezer")
                            .font(.system(size: 16, weight: .bold))
                            .foregroundColor(ink.accent)
                        Text("A home-based Fellowship holding in Magere Seeta. Come fellowship with us.")
                            .font(.system(size: 13.5))
                            .foregroundColor(ink.muted)
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(ink.surface)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }

                Text("Latest Message")
                    .font(.system(size: 22, weight: .bold))
                    .foregroundColor(ink.text)

                VStack(alignment: .leading, spacing: 10) {
                    ZStack {
                        LinearGradient(
                            colors: [Color(hex: 0x0A304E), Color(hex: 0x030A12)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                        Image(systemName: "play.fill")
                            .font(.system(size: 22))
                            .foregroundColor(.white)
                            .frame(width: 58, height: 58)
                            .background(Color.black.opacity(0.35))
                            .clipShape(Circle())
                    }
                    .aspectRatio(16 / 9, contentMode: .fit)
                    .clipShape(RoundedRectangle(cornerRadius: 14))

                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(latest.title)
                                .font(.system(size: 17, weight: .bold))
                                .foregroundColor(ink.text)
                            Text("\(latest.speaker)  |  \(latest.date)  |  \(latest.duration)")
                                .font(.system(size: 12.5))
                                .foregroundColor(ink.muted)
                        }
                        Spacer()
                        Image(systemName: "arrow.down.to.line")
                            .font(.system(size: 18))
                            .foregroundColor(ink.text)
                    }
                }

                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Devotions")
                            .font(.system(size: 22, weight: .bold))
                            .foregroundColor(ink.text)
                        Text("Daily video & text encouragement")
                            .font(.system(size: 13))
                            .foregroundColor(ink.muted)
                    }
                    Spacer()
                    Button(action: { onRequireAdmin { showAddDevotion = true } }) {
                        HStack(spacing: 5) {
                            Image(systemName: "plus")
                            Text("Add")
                        }
                        .font(.system(size: 14, weight: .bold))
                        .foregroundColor(ink.monoSelectedFg)
                        .padding(.horizontal, 14)
                        .frame(height: 36)
                        .background(ink.monoSelectedBg)
                        .clipShape(Capsule())
                    }
                }

                ForEach(devotionStore.items) { devo in
                    VStack(alignment: .leading, spacing: 8) {
                        Text("TEXT DEVOTION  ·  \(devo.scripture.uppercased())")
                            .font(.system(size: 11, weight: .bold))
                            .foregroundColor(ink.accent)
                        Text(devo.title)
                            .font(.system(size: 17, weight: .bold))
                            .foregroundColor(ink.text)
                        Text(devo.body)
                            .font(.system(size: 14))
                            .foregroundColor(ink.muted)
                            .lineLimit(3)
                        Text("\(devo.author) · \(devo.date)")
                            .font(.system(size: 12))
                            .foregroundColor(ink.faint)
                    }
                    .padding(16)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(ink.surface)
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 16)
            .padding(.bottom, 100)
        }
        .sheet(isPresented: $showAddDevotion) {
            NewDevotionSheet(ink: ink) { item in
                devotionStore.add(item)
                showAddDevotion = false
            }
            .presentationDetents([.large])
            .presentationDragIndicator(.visible)
        }
    }
}

struct NewDevotionSheet: View {
    let ink: InkPalette
    let onPublish: (DevotionItem) -> Void

    @State private var title = ""
    @State private var scripture = ""
    @State private var bodyText = ""
    @State private var author = "Pastor Penny"
    @State private var type: DevotionType = .text

    var body: some View {
        ZStack {
            sheetBackground(ink: ink)
            VStack(alignment: .leading, spacing: 14) {
                Text("New Devotion")
                    .font(.system(size: 20, weight: .bold))
                    .foregroundColor(ink.text)
                    .frame(maxWidth: .infinity, alignment: .center)

                HStack {
                    typeBtn(.text)
                    Rectangle().fill(ink.accent.opacity(0.6)).frame(width: 1, height: 18)
                    typeBtn(.video)
                }

                TextField("Title (e.g. Peace in the Storm)", text: $title)
                    .padding(12).background(ink.surface2).foregroundColor(ink.text)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                TextField("Scripture reference (optional, e.g. John 14:27)", text: $scripture)
                    .padding(12).background(ink.surface2).foregroundColor(ink.text)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                TextEditor(text: $bodyText)
                    .frame(minHeight: 110)
                    .scrollContentBackground(.hidden)
                    .padding(10)
                    .background(ink.surface2)
                    .foregroundColor(ink.text)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                TextField("Pastor Penny", text: $author)
                    .padding(12).background(ink.surface2).foregroundColor(ink.text)
                    .clipShape(RoundedRectangle(cornerRadius: 10))

                Button {
                    let df = DateFormatter()
                    df.dateFormat = "MMM d, yyyy"
                    onPublish(DevotionItem(
                        title: title.isEmpty ? "Daily Encouragement" : title,
                        scripture: scripture.isEmpty ? "Psalm 23:1" : scripture,
                        body: bodyText,
                        author: author.isEmpty ? "Pastor Penny" : author,
                        date: df.string(from: Date()),
                        type: type
                    ))
                } label: {
                    Text("Publish Devotion")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(ink.monoSelectedFg)
                        .frame(maxWidth: .infinity)
                        .frame(height: 48)
                        .background(ink.monoSelectedBg)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }
                Spacer()
            }
            .padding(20)
        }
    }

    private func typeBtn(_ t: DevotionType) -> some View {
        Button(action: { type = t }) {
            Text(type == t ? "• \(t.rawValue)" : t.rawValue)
                .font(.system(size: 14, weight: type == t ? .bold : .medium))
                .foregroundColor(ink.text)
                .frame(maxWidth: .infinity)
        }
    }
}
