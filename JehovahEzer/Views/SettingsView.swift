import SwiftUI

struct SettingsView: View {
    @EnvironmentObject var settingsStore: SettingsStore
    let onClose: () -> Void
    private var ink: InkPalette { settingsStore.ink }

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                HStack(spacing: 10) {
                    Button(action: onClose) {
                        Image(systemName: "chevron.left")
                            .font(.system(size: 18, weight: .semibold))
                            .foregroundColor(ink.text)
                    }
                    Text("Appearance")
                        .font(.system(size: 28, weight: .bold))
                        .foregroundColor(ink.text)
                }

                // Theme
                section("Theme", hint: "Dark, AMOLED black, or Warm Paper: \(settingsStore.settings.themeMode.rawValue).") {
                    HStack {
                        ForEach(ThemeMode.allCases, id: \.self) { mode in
                            Button(action: { settingsStore.settings.themeMode = mode }) {
                                Text(settingsStore.settings.themeMode == mode ? "• \(mode.rawValue)" : mode.rawValue)
                                    .font(.system(size: 14, weight: settingsStore.settings.themeMode == mode ? .bold : .medium))
                                    .foregroundColor(ink.text)
                                    .frame(maxWidth: .infinity)
                            }
                        }
                    }
                }

                // Accent shade
                section("Accent shade", hint: "Applies to active icons, buttons, and highlights.") {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 10) {
                            ForEach(accentShades) { shade in
                                let on = settingsStore.settings.accentHex == shade.hex
                                Circle()
                                    .fill(shade.color)
                                    .frame(width: 34, height: 34)
                                    .overlay(Image(systemName: "checkmark").font(.system(size: 13, weight: .bold)).foregroundColor(.white).opacity(on ? 1 : 0))
                                    .padding(3)
                                    .background(on ? ink.text.opacity(0.18) : .clear)
                                    .clipShape(Circle())
                                    .onTapGesture { settingsStore.settings.accentHex = shade.hex }
                            }
                        }
                    }
                }

                // Ambient background
                section("Ambient background", hint: "Soft gradient wash behind content pages & sheets.") {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 10) {
                            ForEach(bgGradients, id: \.self) { preset in
                                let on = settingsStore.settings.bgGradient == preset
                                let swatch = bgGradientSwatch(preset)
                                ZStack {
                                    if let swatch {
                                        Circle().fill(LinearGradient(colors: swatch, startPoint: .topLeading, endPoint: .bottomTrailing))
                                    } else {
                                        Circle().fill(ink.surface2)
                                    }
                                    if on {
                                        Image(systemName: "checkmark").font(.system(size: 13, weight: .bold)).foregroundColor(.white)
                                    }
                                }
                                .frame(width: 34, height: 34)
                                .padding(3)
                                .background(on ? ink.text.opacity(0.18) : .clear)
                                .clipShape(Circle())
                                .onTapGesture { settingsStore.settings.bgGradient = preset }
                            }
                        }
                    }
                }

                // Navigation bar
                section("Navigation bar", hint: "Shape of the bottom bar: \(settingsStore.settings.navStyle.rawValue).") {
                    HStack {
                        ForEach(NavStyle.allCases, id: \.self) { style in
                            Button(action: { settingsStore.settings.navStyle = style }) {
                                Text(settingsStore.settings.navStyle == style ? "• \(style.rawValue)" : style.rawValue)
                                    .font(.system(size: 14, weight: settingsStore.settings.navStyle == style ? .bold : .medium))
                                    .foregroundColor(ink.text)
                                    .frame(maxWidth: .infinity)
                            }
                        }
                    }
                }

                section("About Jehovah Ezer", hint: "Native SwiftUI iOS edition (branch: Swift)") {
                    Text("Version 1.0.0 · Hwezah/Fellowship")
                        .font(.system(size: 13))
                        .foregroundColor(ink.muted)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 16)
            .padding(.bottom, 100)
        }
    }

    private func section<C: View>(_ title: String, hint: String, @ViewBuilder content: () -> C) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title).font(.system(size: 17, weight: .bold)).foregroundColor(ink.text)
            Text(hint).font(.system(size: 13)).foregroundColor(ink.muted)
            content().padding(.top, 4)
        }
    }
}
