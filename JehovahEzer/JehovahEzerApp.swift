import SwiftUI

@main
struct JehovahEzerApp: App {
    @StateObject private var settingsStore = SettingsStore()
    @StateObject private var bibleStore = BibleStore()
    @StateObject private var prepStore = PrepStore()
    @StateObject private var devotionStore = DevotionStore()

    var body: some Scene {
        WindowGroup {
            MainRootView()
                .environmentObject(settingsStore)
                .environmentObject(bibleStore)
                .environmentObject(prepStore)
                .environmentObject(devotionStore)
                .preferredColorScheme(settingsStore.settings.themeMode == .paper ? .light : .dark)
        }
    }
}
