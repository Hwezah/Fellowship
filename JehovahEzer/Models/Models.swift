import Foundation
import CryptoKit

struct MessageItem: Identifiable, Hashable {
    let id: String
    let title: String
    let speaker: String
    let date: String
    let duration: String
    let description: String
    let videoUrl: String?
}

enum DemoContent {
    static let messages: [MessageItem] = [
        MessageItem(
            id: "msg_1",
            title: "Walking in Grace Together",
            speaker: "Elder David",
            date: "December 20, 2026",
            duration: "27:38",
            description: "Anchoring our families in truth, prayer, and steady fellowship through every season.",
            videoUrl: nil
        ),
        MessageItem(
            id: "msg_2",
            title: "Our Helper in Every Season",
            speaker: "Pastor Penny",
            date: "December 13, 2026",
            duration: "34:12",
            description: "A reflection on Psalm 121 and lifting our eyes toward God's unfailing faithfulness.",
            videoUrl: nil
        ),
        MessageItem(
            id: "msg_3",
            title: "Rooted in the Word",
            speaker: "Elder Mark",
            date: "December 6, 2026",
            duration: "29:45",
            description: "Building daily habits of Scripture reading, prayer, and encouragement in Magere Seeta.",
            videoUrl: nil
        )
    ]
}

enum DevotionType: String, Codable {
    case text = "Text block"
    case video = "Video block"
}

struct DevotionItem: Identifiable, Codable, Hashable {
    var id: String = UUID().uuidString
    var title: String
    var scripture: String
    var body: String
    var author: String
    var date: String
    var type: DevotionType = .text
    var videoUrl: String? = nil
}

final class DevotionStore: ObservableObject {
    @Published var items: [DevotionItem] = []
    private let key = "jehovah_ezer_devotions_v1"

    init() {
        load()
    }

    func load() {
        if let data = UserDefaults.standard.data(forKey: key),
           let decoded = try? JSONDecoder().decode([DevotionItem].self, from: data),
           !decoded.isEmpty {
            items = decoded
            return
        }
        items = [
            DevotionItem(
                title: "Quiet Strength for Today",
                scripture: "Isaiah 40:31",
                body: "Before the rush of the day begins, take two quiet minutes to hand your schedule to God. Renewal rarely comes from doing more — it comes from trusting the One who carries you.",
                author: "Elder David",
                date: "Dec 24, 2026",
                type: .text
            )
        ]
    }

    func add(_ item: DevotionItem) {
        items.insert(item, at: 0)
        if let data = try? JSONEncoder().encode(items) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }

    func delete(id: String) {
        items.removeAll { $0.id == id }
        if let data = try? JSONEncoder().encode(items) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }
}

enum AdminLock {
    // Pre-locked password hash matching Android (SHA-256 of "fellowship:J3hovahEz3r!")
    private static let masterHash = hash("J3hovahEz3r!")
    private static let unlockedSessionKey = "jehovah_ezer_admin_unlocked"

    static func hash(_ text: String) -> String {
        let data = Data(("fellowship:" + text).utf8)
        let digest = SHA256.hash(data: data)
        return digest.map { String(format: "%02x", $0) }.joined()
    }

    static func verify(_ input: String) -> Bool {
        let trimmed = input.trimmingCharacters(in: .whitespacesAndNewlines)
        return hash(trimmed) == masterHash
    }

    static var isUnlockedThisSession: Bool {
        get { UserDefaults.standard.bool(forKey: unlockedSessionKey) }
        set { UserDefaults.standard.set(newValue, forKey: unlockedSessionKey) }
    }
}

struct BibleBook: Identifiable, Hashable {
    let id: String
    let english: String
    let luganda: String
    let category: String
    let chapters: Int
    let oldTestament: Bool
}

struct BibleVerse: Identifiable, Hashable {
    var id: Int { verse }
    let verse: Int
    let english: String
    let luganda: String
}

final class BibleStore: ObservableObject {
    @Published var activeBook: BibleBook = BibleStore.books.last! // Revelation
    @Published var activeChapter: Int = 1
    @Published var verses: [BibleVerse] = []
    @Published var isLoading: Bool = false
    @Published var errorText: String? = nil

    static let books: [BibleBook] = [
        // Old Testament (39)
        BibleBook(id: "gen", english: "Genesis", luganda: "Olubereberye", category: "LAW", chapters: 50, oldTestament: true),
        BibleBook(id: "exo", english: "Exodus", luganda: "Okuva", category: "LAW", chapters: 40, oldTestament: true),
        BibleBook(id: "lev", english: "Leviticus", luganda: "Ebyabaleevi", category: "LAW", chapters: 27, oldTestament: true),
        BibleBook(id: "num", english: "Numbers", luganda: "Okubala", category: "LAW", chapters: 36, oldTestament: true),
        BibleBook(id: "deu", english: "Deuteronomy", luganda: "Ekyamateeka", category: "LAW", chapters: 34, oldTestament: true),
        BibleBook(id: "jos", english: "Joshua", luganda: "Yoswa", category: "HISTORY", chapters: 24, oldTestament: true),
        BibleBook(id: "jdg", english: "Judges", luganda: "Ekyabalamuzi", category: "HISTORY", chapters: 21, oldTestament: true),
        BibleBook(id: "rut", english: "Ruth", luganda: "Luusi", category: "HISTORY", chapters: 4, oldTestament: true),
        BibleBook(id: "1sa", english: "1 Samuel", luganda: "1 Samwiri", category: "HISTORY", chapters: 31, oldTestament: true),
        BibleBook(id: "2sa", english: "2 Samuel", luganda: "2 Samwiri", category: "HISTORY", chapters: 24, oldTestament: true),
        BibleBook(id: "1ki", english: "1 Kings", luganda: "1 Bassekabaka", category: "HISTORY", chapters: 22, oldTestament: true),
        BibleBook(id: "2ki", english: "2 Kings", luganda: "2 Bassekabaka", category: "HISTORY", chapters: 25, oldTestament: true),
        BibleBook(id: "1ch", english: "1 Chronicles", luganda: "1 Ebyomumirembe", category: "HISTORY", chapters: 29, oldTestament: true),
        BibleBook(id: "2ch", english: "2 Chronicles", luganda: "2 Ebyomumirembe", category: "HISTORY", chapters: 36, oldTestament: true),
        BibleBook(id: "ezr", english: "Ezra", luganda: "Ezera", category: "HISTORY", chapters: 10, oldTestament: true),
        BibleBook(id: "neh", english: "Nehemiah", luganda: "Nekkemiya", category: "HISTORY", chapters: 13, oldTestament: true),
        BibleBook(id: "est", english: "Esther", luganda: "Eseza", category: "HISTORY", chapters: 10, oldTestament: true),
        BibleBook(id: "job", english: "Job", luganda: "Yobu", category: "POETRY", chapters: 42, oldTestament: true),
        BibleBook(id: "psa", english: "Psalms", luganda: "Zabbuli", category: "POETRY", chapters: 150, oldTestament: true),
        BibleBook(id: "pro", english: "Proverbs", luganda: "Engero", category: "POETRY", chapters: 31, oldTestament: true),
        BibleBook(id: "ecc", english: "Ecclesiastes", luganda: "Omubuulizi", category: "POETRY", chapters: 12, oldTestament: true),
        BibleBook(id: "sng", english: "Song of Solomon", luganda: "Oluyimba lwa Sulemaani", category: "POETRY", chapters: 8, oldTestament: true),
        BibleBook(id: "isa", english: "Isaiah", luganda: "Isaaya", category: "PROPHECY", chapters: 66, oldTestament: true),
        BibleBook(id: "jer", english: "Jeremiah", luganda: "Yeremiya", category: "PROPHECY", chapters: 52, oldTestament: true),
        BibleBook(id: "lam", english: "Lamentations", luganda: "Okukungubaga", category: "PROPHECY", chapters: 5, oldTestament: true),
        BibleBook(id: "ezk", english: "Ezekiel", luganda: "Ezekyeri", category: "PROPHECY", chapters: 48, oldTestament: true),
        BibleBook(id: "dan", english: "Daniel", luganda: "Danyeri", category: "PROPHECY", chapters: 12, oldTestament: true),
        BibleBook(id: "hos", english: "Hosea", luganda: "Koseya", category: "PROPHECY", chapters: 14, oldTestament: true),
        BibleBook(id: "jol", english: "Joel", luganda: "Yoweeri", category: "PROPHECY", chapters: 3, oldTestament: true),
        BibleBook(id: "amo", english: "Amos", luganda: "Amosi", category: "PROPHECY", chapters: 9, oldTestament: true),
        BibleBook(id: "oba", english: "Obadiah", luganda: "Obadiya", category: "PROPHECY", chapters: 1, oldTestament: true),
        BibleBook(id: "jon", english: "Jonah", luganda: "Yona", category: "PROPHECY", chapters: 4, oldTestament: true),
        BibleBook(id: "mic", english: "Micah", luganda: "Mikka", category: "PROPHECY", chapters: 7, oldTestament: true),
        BibleBook(id: "nam", english: "Nahum", luganda: "Nakumu", category: "PROPHECY", chapters: 3, oldTestament: true),
        BibleBook(id: "hab", english: "Habakkuk", luganda: "Kaabakuuku", category: "PROPHECY", chapters: 3, oldTestament: true),
        BibleBook(id: "zep", english: "Zephaniah", luganda: "Zeffaniya", category: "PROPHECY", chapters: 3, oldTestament: true),
        BibleBook(id: "hag", english: "Haggai", luganda: "Kaggayi", category: "PROPHECY", chapters: 2, oldTestament: true),
        BibleBook(id: "zec", english: "Zechariah", luganda: "Zekkaliya", category: "PROPHECY", chapters: 14, oldTestament: true),
        BibleBook(id: "mal", english: "Malachi", luganda: "Malaki", category: "PROPHECY", chapters: 4, oldTestament: true),
        // New Testament (27)
        BibleBook(id: "mat", english: "Matthew", luganda: "Matayo", category: "GOSPEL", chapters: 28, oldTestament: false),
        BibleBook(id: "mrk", english: "Mark", luganda: "Makko", category: "GOSPEL", chapters: 16, oldTestament: false),
        BibleBook(id: "luk", english: "Luke", luganda: "Lukka", category: "GOSPEL", chapters: 24, oldTestament: false),
        BibleBook(id: "jhn", english: "John", luganda: "Yokaana", category: "GOSPEL", chapters: 21, oldTestament: false),
        BibleBook(id: "act", english: "Acts", luganda: "Ebikolwa by'Abatume", category: "HISTORY", chapters: 28, oldTestament: false),
        BibleBook(id: "rom", english: "Romans", luganda: "Abaruumi", category: "LETTER", chapters: 16, oldTestament: false),
        BibleBook(id: "1co", english: "1 Corinthians", luganda: "1 Abakkolinso", category: "LETTER", chapters: 16, oldTestament: false),
        BibleBook(id: "2co", english: "2 Corinthians", luganda: "2 Abakkolinso", category: "LETTER", chapters: 13, oldTestament: false),
        BibleBook(id: "gal", english: "Galatians", luganda: "Abaggalatiya", category: "LETTER", chapters: 6, oldTestament: false),
        BibleBook(id: "eph", english: "Ephesians", luganda: "Abaefeso", category: "LETTER", chapters: 6, oldTestament: false),
        BibleBook(id: "php", english: "Philippians", luganda: "Abafiripi", category: "LETTER", chapters: 4, oldTestament: false),
        BibleBook(id: "col", english: "Colossians", luganda: "Abakkolosaayi", category: "LETTER", chapters: 4, oldTestament: false),
        BibleBook(id: "1th", english: "1 Thessalonians", luganda: "1 Abasessalonika", category: "LETTER", chapters: 5, oldTestament: false),
        BibleBook(id: "2th", english: "2 Thessalonians", luganda: "2 Abasessalonika", category: "LETTER", chapters: 3, oldTestament: false),
        BibleBook(id: "1ti", english: "1 Timothy", luganda: "1 Timoseewo", category: "LETTER", chapters: 6, oldTestament: false),
        BibleBook(id: "2ti", english: "2 Timothy", luganda: "2 Timoseewo", category: "LETTER", chapters: 4, oldTestament: false),
        BibleBook(id: "tit", english: "Titus", luganda: "Tito", category: "LETTER", chapters: 3, oldTestament: false),
        BibleBook(id: "phm", english: "Philemon", luganda: "Firemooni", category: "LETTER", chapters: 1, oldTestament: false),
        BibleBook(id: "heb", english: "Hebrews", luganda: "Abaebbulaniya", category: "LETTER", chapters: 13, oldTestament: false),
        BibleBook(id: "jas", english: "James", luganda: "Yakobo", category: "LETTER", chapters: 5, oldTestament: false),
        BibleBook(id: "1pe", english: "1 Peter", luganda: "1 Peetero", category: "LETTER", chapters: 5, oldTestament: false),
        BibleBook(id: "2pe", english: "2 Peter", luganda: "2 Peetero", category: "LETTER", chapters: 3, oldTestament: false),
        BibleBook(id: "1jn", english: "1 John", luganda: "1 Yokaana", category: "LETTER", chapters: 5, oldTestament: false),
        BibleBook(id: "2jn", english: "2 John", luganda: "2 Yokaana", category: "LETTER", chapters: 1, oldTestament: false),
        BibleBook(id: "3jn", english: "3 John", luganda: "3 Yokaana", category: "LETTER", chapters: 1, oldTestament: false),
        BibleBook(id: "jud", english: "Jude", luganda: "Yuda", category: "LETTER", chapters: 1, oldTestament: false),
        BibleBook(id: "rev", english: "Revelation", luganda: "Okubikkulirwa", category: "PROPHECY", chapters: 22, oldTestament: false)
    ]

    init() {
        if let john = Self.books.first(where: { $0.id == "jhn" }) {
            activeBook = john
            activeChapter = 1
        }
        Task { await loadChapter(book: activeBook, chapter: activeChapter) }
    }

    @MainActor
    func loadChapter(book: BibleBook, chapter: Int) async {
        activeBook = book
        activeChapter = min(max(chapter, 1), book.chapters)
        isLoading = true
        errorText = nil
        let ref = "\(book.english) \(activeChapter)".addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? "\(book.english)%20\(activeChapter)"
        guard let url = URL(string: "https://bible-api.com/\(ref)") else {
            isLoading = false
            return
        }
        do {
            let (data, _) = try await URLSession.shared.data(from: url)
            if let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
               let arr = json["verses"] as? [[String: Any]] {
                verses = arr.compactMap { v in
                    guard let num = v["verse"] as? Int,
                          let text = v["text"] as? String else { return nil }
                    let cleaned = text.replacingOccurrences(of: "\n", with: " ").trimmingCharacters(in: .whitespacesAndNewlines)
                    return BibleVerse(verse: num, english: cleaned, luganda: "")
                }
            }
        } catch {
            errorText = "Offline — connect to load \(book.english) \(activeChapter)."
        }
        isLoading = false
    }
}
