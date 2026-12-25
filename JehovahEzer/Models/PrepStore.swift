import Foundation
import UIKit

struct PrepHighlight: Identifiable, Codable, Hashable {
    var id: String = UUID().uuidString
    var text: String
    var colorIndex: Int = 0 // 0=Gold, 1=Green, 2=Blue, 3=Red
}

struct PrepNote: Identifiable, Codable, Hashable {
    var id: String = UUID().uuidString
    var title: String = ""
    var scripture: String = ""
    var body: String = ""
    var category: String = "Sermon"
    var highlights: [PrepHighlight] = []
    var updatedAt: Date = Date()
}

enum PrepExportFormat: String, CaseIterable, Identifiable {
    case pdf, markdown, text, html
    var id: String { rawValue }
    var label: String {
        switch self {
        case .pdf: return "PDF Manuscript (.pdf)"
        case .markdown: return "Markdown (.md)"
        case .text: return "Plain Text (.txt)"
        case .html: return "Printable Handout (.html)"
        }
    }
    var ext: String {
        switch self {
        case .pdf: return "pdf"
        case .markdown: return "md"
        case .text: return "txt"
        case .html: return "html"
        }
    }
}

final class PrepStore: ObservableObject {
    @Published var notes: [PrepNote] = []
    static let categories = ["Sermon", "Study", "Outline", "Illustration", "Prayer"]
    static let highlightHexes: [UInt32] = [0xF6D55C, 0x56C596, 0x5DADE2, 0xE57373]
    static let highlightNames = ["Gold", "Green", "Blue", "Red"]

    private let key = "jehovah_ezer_prep_notes_v1"

    init() { load() }

    func load() {
        if let data = UserDefaults.standard.data(forKey: key),
           let decoded = try? JSONDecoder().decode([PrepNote].self, from: data) {
            notes = decoded.sorted { $0.updatedAt > $1.updatedAt }
            return
        }
        notes = [
            PrepNote(
                title: "Sunday Sermon Prep",
                scripture: "Psalm 121:1-2",
                body: "# Opening\nWelcome the church family and introduce today's theme: Our Helper.\n\n# Main Points\n• God watches over us even in quiet seasons\n• Lifting our eyes shifts fear into faith\n• Practical prayer for the week ahead",
                category: "Sermon",
                highlights: [
                    PrepHighlight(text: "My help comes from the LORD, the Maker of heaven and earth.", colorIndex: 0)
                ]
            )
        ]
    }

    func upsert(_ note: PrepNote) {
        var copy = note
        copy.updatedAt = Date()
        if let idx = notes.firstIndex(where: { $0.id == copy.id }) {
            notes[idx] = copy
        } else {
            notes.insert(copy, at: 0)
        }
        notes.sort { $0.updatedAt > $1.updatedAt }
        save()
    }

    func delete(id: String) {
        notes.removeAll { $0.id == id }
        save()
    }

    private func save() {
        if let data = try? JSONEncoder().encode(notes) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }

    static func wordCount(_ text: String) -> Int {
        text.split { $0.isWhitespace || $0.isNewline }.count
    }

    static func estimateMinutes(_ text: String) -> Int {
        let wc = wordCount(text)
        return wc == 0 ? 0 : max(1, (wc + 129) / 130)
    }

    static func exportURL(for note: PrepNote, format: PrepExportFormat) -> URL? {
        let safe = (note.title.isEmpty ? "sermon-prep" : note.title)
            .replacingOccurrences(of: " ", with: "_")
            .filter { $0.isLetter || $0.isNumber || $0 == "_" || $0 == "-" }
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("\(safe).\(format.ext)")
        do {
            switch format {
            case .text:
                let s = "\(note.title)\nScripture: \(note.scripture)\n\n\(note.body)\n"
                try s.write(to: url, atomically: true, encoding: .utf8)
            case .markdown:
                let hl = note.highlights.map { "- **[\(highlightNames[min($0.colorIndex, 3)])]** \"\($0.text)\"" }.joined(separator: "\n")
                let s = "# \(note.title)\n> **Scripture:** \(note.scripture)\n\n\(note.body)\n\n## Highlights\n\(hl)\n"
                try s.write(to: url, atomically: true, encoding: .utf8)
            case .html:
                let s = "<!doctype html><html><body style='font-family:-apple-system,sans-serif;max-width:720px;margin:32px auto;'><h1>\(note.title)</h1><h3 style='color:#781317;'>\(note.scripture)</h3><pre style='white-space:pre-wrap;font-family:inherit;'>\(note.body)</pre></body></html>"
                try s.write(to: url, atomically: true, encoding: .utf8)
            case .pdf:
                let renderer = UIGraphicsPDFRenderer(bounds: CGRect(x: 0, y: 0, width: 595, height: 842))
                try renderer.writePDF(to: url) { ctx in
                    ctx.beginPage()
                    let titleAttrs: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 22)]
                    let scriptAttrs: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 13), .foregroundColor: UIColor(red: 0.47, green: 0.07, blue: 0.09, alpha: 1)]
                    let bodyAttrs: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: 12)]
                    (note.title.isEmpty ? "Untitled Sermon Prep" : note.title).draw(in: CGRect(x: 48, y: 48, width: 499, height: 40), withAttributes: titleAttrs)
                    note.scripture.draw(in: CGRect(x: 48, y: 84, width: 499, height: 24), withAttributes: scriptAttrs)
                    note.body.draw(in: CGRect(x: 48, y: 120, width: 499, height: 670), withAttributes: bodyAttrs)
                }
            }
            return url
        } catch {
            return nil
        }
    }
}
