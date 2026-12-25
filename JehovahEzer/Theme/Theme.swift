import SwiftUI

enum ThemeMode: String, Codable, CaseIterable {
    case dark = "Dark"
    case amoled = "AMOLED"
    case paper = "Warm Paper"
}

enum NavStyle: String, Codable, CaseIterable {
    case pill = "Pill"
    case splitPill = "Split Pill"
    case flat = "Flat"
}

enum TabBarLook: String, Codable, CaseIterable {
    case frosted = "Frosted"
    case glass = "Glass"
    case gradient = "Gradient"
}

enum BibleLangMode: String, Codable, CaseIterable {
    case english = "ENG"
    case luganda = "LUG"
    case both = "ENG | LUG"
}

struct AccentShade: Identifiable, Hashable {
    let id: String
    let name: String
    let hex: UInt32
    var color: Color { Color(hex: hex) }
}

let accentShades: [AccentShade] = [
    AccentShade(id: "red", name: "Crimson", hex: 0x781317),
    AccentShade(id: "emerald", name: "Emerald", hex: 0x059669),
    AccentShade(id: "coral", name: "Coral", hex: 0xE64A19),
    AccentShade(id: "amber", name: "Amber", hex: 0xD97706),
    AccentShade(id: "terra", name: "Terracotta", hex: 0xB45309),
    AccentShade(id: "rose", name: "Rose", hex: 0xA46874),
    AccentShade(id: "olive", name: "Olive", hex: 0x6B7438)
]

let bgGradients: [String] = ["None", "Blue", "Sunset", "Ocean", "Aurora", "Berry", "Tropical", "Neon", "Solar"]

func bgGradientColors(_ preset: String) -> [Color]? {
    switch preset {
    case "Blue": return [Color(hex: 0x0A5A96).opacity(0.28), Color(hex: 0x040A12).opacity(0.06)]
    case "Sunset": return [Color(hex: 0xFF5E3A).opacity(0.18), Color(hex: 0xE040FB).opacity(0.10), .clear]
    case "Ocean": return [Color(hex: 0x00B4FF).opacity(0.18), Color(hex: 0x5B5CE6).opacity(0.10), .clear]
    case "Aurora": return [Color(hex: 0x00E676).opacity(0.16), Color(hex: 0x2979FF).opacity(0.10), .clear]
    case "Berry": return [Color(hex: 0xFF2D87).opacity(0.18), Color(hex: 0x7C4DFF).opacity(0.10), .clear]
    case "Tropical": return [Color(hex: 0x00F5D4).opacity(0.16), Color(hex: 0xFF6D00).opacity(0.08), .clear]
    case "Neon": return [Color(hex: 0xFF00A8).opacity(0.18), Color(hex: 0x00E5FF).opacity(0.10), .clear]
    case "Solar": return [Color(hex: 0xFF3D00).opacity(0.18), Color(hex: 0xFFEA00).opacity(0.08), .clear]
    default: return nil
    }
}

func bgGradientSwatch(_ preset: String) -> [Color]? {
    switch preset {
    case "Blue": return [Color(hex: 0x0A5A96), Color(hex: 0x040A12)]
    case "Sunset": return [Color(hex: 0xFF5E3A), Color(hex: 0xE040FB), Color(hex: 0xFFB800)]
    case "Ocean": return [Color(hex: 0x00B4FF), Color(hex: 0x5B5CE6), Color(hex: 0x00E5B8)]
    case "Aurora": return [Color(hex: 0x00E676), Color(hex: 0x2979FF), Color(hex: 0xB388FF)]
    case "Berry": return [Color(hex: 0xFF2D87), Color(hex: 0x7C4DFF), Color(hex: 0xFF5252)]
    case "Tropical": return [Color(hex: 0x00F5D4), Color(hex: 0xFF6D00), Color(hex: 0xFEE440)]
    case "Neon": return [Color(hex: 0xFF00A8), Color(hex: 0x00E5FF), Color(hex: 0x7B2FF7)]
    case "Solar": return [Color(hex: 0xFF3D00), Color(hex: 0xFFEA00), Color(hex: 0xFF1744)]
    default: return nil
    }
}

struct AppSettings: Codable {
    var themeMode: ThemeMode = .amoled
    var accentHex: UInt32 = 0x781317
    var bgGradient: String = "None"
    var navStyle: NavStyle = .splitPill
    var tabBarLook: TabBarLook = .frosted
    var bibleLangMode: BibleLangMode = .both
    var bibleFontSize: Double = 16.0
    var accountEmail: String? = nil
    var youtubeHandle: String? = nil
}

struct InkPalette {
    let isDark: Bool
    let bg: Color
    let surface: Color
    let surface2: Color
    let text: Color
    let muted: Color
    let faint: Color
    let stroke: Color
    let accent: Color
    let onAccent: Color
    let monoSelectedBg: Color
    let monoSelectedFg: Color
    let showAmbientOnSheets: Bool

    static func from(_ s: AppSettings) -> InkPalette {
        let accent = Color(hex: s.accentHex)
        let isLight = s.themeMode == .paper
        let showWash = s.bgGradient != "None"
        if isLight {
            return InkPalette(
                isDark: false,
                bg: Color(hex: 0xF5F1EB),
                surface: Color(hex: 0xFFFFFF),
                surface2: Color(hex: 0xEAE4DB),
                text: Color(hex: 0x161412),
                muted: Color(hex: 0x5E5850),
                faint: Color(hex: 0x8A837A),
                stroke: Color.black.opacity(0.10),
                accent: accent,
                onAccent: .white,
                monoSelectedBg: Color(hex: 0x161412),
                monoSelectedFg: .white,
                showAmbientOnSheets: showWash
            )
        } else {
            let bg = s.themeMode == .amoled ? Color.black : Color(hex: 0x0D0D0F)
            return InkPalette(
                isDark: true,
                bg: bg,
                surface: Color(hex: 0x141416),
                surface2: Color(hex: 0x1E1E22),
                text: Color(hex: 0xF5F5F7),
                muted: Color(hex: 0xA8A8B3),
                faint: Color(hex: 0x6E6E78),
                stroke: Color.white.opacity(0.12),
                accent: accent,
                onAccent: .white,
                monoSelectedBg: .white,
                monoSelectedFg: Color(hex: 0x111111),
                showAmbientOnSheets: showWash
            )
        }
    }
}

final class SettingsStore: ObservableObject {
    @Published var settings: AppSettings {
        didSet { save() }
    }

    private let key = "jehovah_ezer_settings_v1"

    var ink: InkPalette { InkPalette.from(settings) }

    init() {
        if let data = UserDefaults.standard.data(forKey: key),
           let decoded = try? JSONDecoder().decode(AppSettings.self, from: data) {
            self.settings = decoded
        } else {
            self.settings = AppSettings()
        }
    }

    private func save() {
        if let data = try? JSONEncoder().encode(settings) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }
}

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255.0,
            green: Double((hex >> 8) & 0xFF) / 255.0,
            blue: Double(hex & 0xFF) / 255.0,
            opacity: alpha
        )
    }
}
