import SwiftUI
import UIKit

enum NavTab: String, CaseIterable {
    case home, library, bible
}

struct MainRootView: View {
    @EnvironmentObject var settingsStore: SettingsStore
    @EnvironmentObject var devotionStore: DevotionStore
    @State private var selectedTab: NavTab = .home
    @State private var isSettingsOpen = false
    @State private var showUploadSheet = false
    @State private var showPrep = false
    @State private var showAddDevotion = false
    @State private var showAdminPrompt = false
    @State private var pendingAdminAction: (() -> Void)? = nil
    @State private var adminInput = ""
    @State private var adminError: String? = nil

    private var ink: InkPalette { settingsStore.ink }

    func requireAdmin(_ action: @escaping () -> Void) {
        if AdminLock.isUnlockedThisSession {
            action()
        } else {
            pendingAdminAction = action
            adminInput = ""
            adminError = nil
            showAdminPrompt = true
        }
    }

    var body: some View {
        ZStack(alignment: .bottom) {
            ink.bg.ignoresSafeArea()
            if !isSettingsOpen, let cols = bgGradientColors(settingsStore.settings.bgGradient) {
                LinearGradient(colors: cols, startPoint: .topLeading, endPoint: .bottomTrailing)
                    .ignoresSafeArea()
            }

            Group {
                if isSettingsOpen {
                    SettingsView(onClose: { isSettingsOpen = false })
                } else {
                    switch selectedTab {
                    case .home:
                        HomeView(
                            showAddDevotion: $showAddDevotion,
                            onRequireAdmin: requireAdmin
                        )
                    case .library:
                        LibraryView()
                    case .bible:
                        BibleView()
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)

            // Split Pill bottom bar matching WatchHub Android design
            if !showPrep {
                SplitPillNavBar(
                    ink: ink,
                    selectedTab: selectedTab,
                    isSettingsOpen: isSettingsOpen,
                    onSelect: { tab in
                        isSettingsOpen = false
                        selectedTab = tab
                    },
                    onPlus: { requireAdmin { showUploadSheet = true } },
                    onSettings: { isSettingsOpen.toggle() }
                )
                .padding(.horizontal, 16)
                .padding(.bottom, 10)
            }
        }
        .sheet(isPresented: $showUploadSheet) {
            UploadActionSheet(
                ink: ink,
                onOpenPrep: {
                    showUploadSheet = false
                    showPrep = true
                },
                onAddDevotion: {
                    showUploadSheet = false
                    isSettingsOpen = false
                    selectedTab = .home
                    showAddDevotion = true
                }
            )
            .presentationDetents([.medium])
            .presentationDragIndicator(.visible)
        }
        .sheet(isPresented: $showAdminPrompt) {
            AdminUnlockSheet(
                ink: ink,
                input: $adminInput,
                error: adminError,
                onUnlock: {
                    if AdminLock.verify(adminInput) {
                        AdminLock.isUnlockedThisSession = true
                        showAdminPrompt = false
                        pendingAdminAction?()
                        pendingAdminAction = nil
                    } else {
                        adminError = "Incorrect admin password"
                    }
                }
            )
            .presentationDetents([.height(270)])
            .presentationDragIndicator(.visible)
        }
        .fullScreenCover(isPresented: $showPrep) {
            PrepView(onBack: { showPrep = false })
        }
    }
}

struct SplitPillNavBar: View {
    let ink: InkPalette
    let selectedTab: NavTab
    let isSettingsOpen: Bool
    let onSelect: (NavTab) -> Void
    let onPlus: () -> Void
    let onSettings: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            HStack(spacing: 0) {
                navBtn(icon: "house.fill", active: !isSettingsOpen && selectedTab == .home) { onSelect(.home) }
                navBtn(icon: "books.vertical.fill", active: !isSettingsOpen && selectedTab == .library) { onSelect(.library) }
                Button(action: onPlus) {
                    Image(systemName: "plus")
                        .font(.system(size: 20, weight: .semibold))
                        .foregroundColor(ink.text)
                        .frame(maxWidth: .infinity)
                        .frame(height: 52)
                }
                navBtn(icon: "book.closed.fill", active: !isSettingsOpen && selectedTab == .bible) { onSelect(.bible) }
            }
            .padding(6)
            .background(ink.surface.opacity(0.94))
            .clipShape(Capsule())
            .overlay(Capsule().stroke(ink.stroke, lineWidth: 1))

            // 3 colored stripes circular Settings button (signature Fellowship icon)
            Button(action: onSettings) {
                VStack(spacing: 4) {
                    Capsule().fill(Color(hex: 0x00C896)).frame(width: 22, height: 3)
                    Capsule().fill(Color(hex: 0xFFB703)).frame(width: 22, height: 3)
                    Capsule().fill(Color(hex: 0xEF476F)).frame(width: 22, height: 3)
                }
                .frame(width: 60, height: 60)
                .background(isSettingsOpen ? ink.monoSelectedBg.opacity(0.18) : ink.surface.opacity(0.94))
                .clipShape(Circle())
                .overlay(Circle().stroke(ink.stroke, lineWidth: 1))
            }
        }
    }

    private func navBtn(icon: String, active: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.system(size: 18, weight: .semibold))
                .foregroundColor(active ? ink.monoSelectedFg : ink.text.opacity(0.82))
                .frame(maxWidth: .infinity)
                .frame(height: 48)
                .background(active ? ink.monoSelectedBg : Color.clear)
                .clipShape(Capsule())
        }
    }
}

struct UploadActionSheet: View {
    let ink: InkPalette
    let onOpenPrep: () -> Void
    let onAddDevotion: () -> Void

    var body: some View {
        ZStack {
            sheetBackground(ink: ink)
            VStack(alignment: .leading, spacing: 6) {
                Text("Share to Jehovah Ezer")
                    .font(.system(size: 20, weight: .bold))
                    .foregroundColor(ink.text)
                    .padding(.bottom, 8)
                actionRow(icon: "pencil.line", title: "Prep", hint: "Sermon notes, highlights, PDF export & share", accent: true, action: onOpenPrep)
                actionRow(icon: "bookmark.fill", title: "Add devotion", hint: "Publish a daily text or video encouragement", accent: false, action: onAddDevotion)
                actionRow(icon: "video.fill", title: "Record video", hint: "Capture a live message with your camera", accent: false) {}
                actionRow(icon: "film.fill", title: "Upload video or audio", hint: "Choose a sermon recording from your iPhone", accent: false) {}
                actionRow(icon: "doc.text.fill", title: "Upload document or notes", hint: "Share PDFs, study guides, or outlines", accent: false) {}
                Spacer()
            }
            .padding(20)
        }
    }

    private func actionRow(icon: String, title: String, hint: String, accent: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: icon)
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundColor(accent ? ink.accent : ink.text)
                    .frame(width: 28)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(.system(size: 15.5, weight: .semibold)).foregroundColor(ink.text)
                    Text(hint).font(.system(size: 12.5)).foregroundColor(ink.muted)
                }
                Spacer()
            }
            .padding(.vertical, 10)
        }
    }
}

struct AdminUnlockSheet: View {
    let ink: InkPalette
    @Binding var input: String
    let error: String?
    let onUnlock: () -> Void

    var body: some View {
        ZStack {
            sheetBackground(ink: ink)
            VStack(alignment: .leading, spacing: 14) {
                Text("Admin Unlock")
                    .font(.system(size: 20, weight: .bold))
                    .foregroundColor(ink.text)
                Text("Enter the admin password to manage content.")
                    .font(.system(size: 13.5))
                    .foregroundColor(ink.muted)
                SecureField("Password", text: $input)
                    .padding(12)
                    .background(ink.surface2)
                    .foregroundColor(ink.text)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                if let error {
                    Text(error).font(.system(size: 12.5)).foregroundColor(Color(hex: 0xEF476F))
                }
                Button(action: onUnlock) {
                    Text("Unlock")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(ink.monoSelectedFg)
                        .frame(maxWidth: .infinity)
                        .frame(height: 46)
                        .background(ink.monoSelectedBg)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }
                Spacer()
            }
            .padding(20)
        }
    }
}

@ViewBuilder
func sheetBackground(ink: InkPalette) -> some View {
    ZStack {
        ink.surface.ignoresSafeArea()
        if ink.showAmbientOnSheets && ink.isDark {
            LinearGradient(
                colors: [ink.accent.opacity(0.14), .clear],
                startPoint: .top,
                endPoint: .center
            )
            .ignoresSafeArea()
        }
    }
}

struct ShareSheet: UIViewControllerRepresentable {
    let items: [Any]
    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }
    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
