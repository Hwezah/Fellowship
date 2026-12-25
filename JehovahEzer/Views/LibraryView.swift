import SwiftUI

struct LibraryView: View {
    @EnvironmentObject var settingsStore: SettingsStore
    @State private var search = ""
    @State private var selectedMsg: MessageItem? = nil

    private var ink: InkPalette { settingsStore.ink }

    private var filtered: [MessageItem] {
        let q = search.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if q.isEmpty { return DemoContent.messages }
        return DemoContent.messages.filter {
            $0.title.lowercased().contains(q) || $0.speaker.lowercased().contains(q)
        }
    }

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 14) {
                Text("Library")
                    .font(.system(size: 32, weight: .bold))
                    .foregroundColor(ink.text)

                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass").foregroundColor(ink.muted)
                    TextField("Search messages, speakers...", text: $search)
                        .foregroundColor(ink.text)
                }
                .padding(.horizontal, 14)
                .frame(height: 44)
                .background(ink.surface2)
                .clipShape(Capsule())

                ForEach(filtered) { msg in
                    Button(action: { selectedMsg = msg }) {
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text(msg.title)
                                    .font(.system(size: 16, weight: .bold))
                                    .foregroundColor(ink.text)
                                Spacer()
                                Text(msg.duration)
                                    .font(.system(size: 12))
                                    .foregroundColor(ink.faint)
                            }
                            Text("\(msg.speaker) · \(msg.date)")
                                .font(.system(size: 12.5, weight: .semibold))
                                .foregroundColor(ink.accent)
                            Text(msg.description)
                                .font(.system(size: 13))
                                .foregroundColor(ink.muted)
                                .lineLimit(2)
                        }
                        .padding(14)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(ink.surface)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 16)
            .padding(.bottom, 100)
        }
        .sheet(item: $selectedMsg) { msg in
            ZStack {
                sheetBackground(ink: ink)
                VStack(alignment: .leading, spacing: 12) {
                    Text(msg.title).font(.system(size: 20, weight: .bold)).foregroundColor(ink.text)
                    Text("\(msg.speaker) · \(msg.date) · \(msg.duration)")
                        .font(.system(size: 13)).foregroundColor(ink.accent)
                    Text(msg.description).font(.system(size: 14.5)).foregroundColor(ink.muted)
                    Spacer()
                }
                .padding(20)
            }
            .presentationDetents([.medium])
            .presentationDragIndicator(.visible)
        }
    }
}
