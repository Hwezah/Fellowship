package com.fellowship.app.model

import com.fellowship.app.ui.theme.BibleLangMode

data class BibleBook(
    val id: String,
    val english: String,
    val luganda: String,
    val chapters: Int,
    val oldTestament: Boolean
)

data class BibleVerse(
    val bookId: String,
    val bookEnglish: String,
    val bookLuganda: String,
    val chapter: Int,
    val verse: Int,
    val english: String,
    val luganda: String
)

object BibleData {
    val books = listOf(
        // Old Testament (39)
        BibleBook("gen", "Genesis", "Olubereberye", 50, true),
        BibleBook("exo", "Exodus", "Okuva", 40, true),
        BibleBook("lev", "Leviticus", "Ebyabaleevi", 27, true),
        BibleBook("num", "Numbers", "Okubala", 36, true),
        BibleBook("deu", "Deuteronomy", "Ekyamateeka", 34, true),
        BibleBook("jos", "Joshua", "Yoswa", 24, true),
        BibleBook("jdg", "Judges", "Ekyabalamuzi", 21, true),
        BibleBook("rut", "Ruth", "Luusi", 4, true),
        BibleBook("1sa", "1 Samuel", "1 Samwiri", 31, true),
        BibleBook("2sa", "2 Samuel", "2 Samwiri", 24, true),
        BibleBook("1ki", "1 Kings", "1 Bassekabaka", 22, true),
        BibleBook("2ki", "2 Kings", "2 Bassekabaka", 25, true),
        BibleBook("1ch", "1 Chronicles", "1 Ebyomumirembe", 29, true),
        BibleBook("2ch", "2 Chronicles", "2 Ebyomumirembe", 36, true),
        BibleBook("ezr", "Ezra", "Ezera", 10, true),
        BibleBook("neh", "Nehemiah", "Nekkemiya", 13, true),
        BibleBook("est", "Esther", "Eseza", 10, true),
        BibleBook("job", "Job", "Yobu", 42, true),
        BibleBook("psa", "Psalms", "Zabbuli", 150, true),
        BibleBook("pro", "Proverbs", "Engero", 31, true),
        BibleBook("ecc", "Ecclesiastes", "Omubuulizi", 12, true),
        BibleBook("sng", "Song of Solomon", "Oluyimba lwa Sulemaani", 8, true),
        BibleBook("isa", "Isaiah", "Isaaya", 66, true),
        BibleBook("jer", "Jeremiah", "Yeremiya", 52, true),
        BibleBook("lam", "Lamentations", "Okukungubaga", 5, true),
        BibleBook("ezk", "Ezekiel", "Ezeekyeri", 48, true),
        BibleBook("dan", "Daniel", "Danyeri", 12, true),
        BibleBook("hos", "Hosea", "Koseya", 14, true),
        BibleBook("jol", "Joel", "Yoweeri", 3, true),
        BibleBook("amo", "Amos", "Amosi", 9, true),
        BibleBook("oba", "Obadiah", "Obadiya", 1, true),
        BibleBook("jon", "Jonah", "Yona", 4, true),
        BibleBook("mic", "Micah", "Mikka", 7, true),
        BibleBook("nah", "Nahum", "Nakumu", 3, true),
        BibleBook("hab", "Habakkuk", "Kaabakuuku", 3, true),
        BibleBook("zep", "Zephaniah", "Zeffaniya", 3, true),
        BibleBook("hag", "Haggai", "Kaggayi", 2, true),
        BibleBook("zec", "Zechariah", "Zekkaliya", 14, true),
        BibleBook("mal", "Malachi", "Malaki", 4, true),
        // New Testament (27)
        BibleBook("mat", "Matthew", "Matayo", 28, false),
        BibleBook("mrk", "Mark", "Makko", 16, false),
        BibleBook("luk", "Luke", "Lukka", 24, false),
        BibleBook("jhn", "John", "Yokaana", 21, false),
        BibleBook("act", "Acts", "Ebikolwa by'Abatume", 28, false),
        BibleBook("rom", "Romans", "Abaruumi", 16, false),
        BibleBook("1co", "1 Corinthians", "1 Abakkolinso", 16, false),
        BibleBook("2co", "2 Corinthians", "2 Abakkolinso", 13, false),
        BibleBook("gal", "Galatians", "Abaggalatiya", 6, false),
        BibleBook("eph", "Ephesians", "Abaefeso", 6, false),
        BibleBook("php", "Philippians", "Abafiripi", 4, false),
        BibleBook("col", "Colossians", "Abakkolosaayi", 4, false),
        BibleBook("1th", "1 Thessalonians", "1 Abasessaloniika", 5, false),
        BibleBook("2th", "2 Thessalonians", "2 Abasessaloniika", 3, false),
        BibleBook("1ti", "1 Timothy", "1 Timoseewo", 6, false),
        BibleBook("2ti", "2 Timothy", "2 Timoseewo", 4, false),
        BibleBook("tit", "Titus", "Tito", 3, false),
        BibleBook("phm", "Philemon", "Firemooni", 1, false),
        BibleBook("heb", "Hebrews", "Abaebbulaniya", 13, false),
        BibleBook("jas", "James", "Yakobo", 5, false),
        BibleBook("1pe", "1 Peter", "1 Peetero", 5, false),
        BibleBook("2pe", "2 Peter", "2 Peetero", 3, false),
        BibleBook("1jn", "1 John", "1 Yokaana", 5, false),
        BibleBook("2jn", "2 John", "2 Yokaana", 1, false),
        BibleBook("3jn", "3 John", "3 Yokaana", 1, false),
        BibleBook("jud", "Jude", "Yuda", 1, false),
        BibleBook("rev", "Revelation", "Okubikkulirwa", 22, false)
    )

    // Bundled bilingual sample verses (KJV / Bayibuli Entukuvu). Full JSON dataset can be dropped into assets/bible/ later.
    val sampleVerses = listOf(
        BibleVerse("gen", "Genesis", "Olubereberye", 1, 1,
            "In the beginning God created the heaven and the earth.",
            "Ku lubereberye Katonda yatonda eggulu n'ensi."),
        BibleVerse("psa", "Psalms", "Zabbuli", 23, 1,
            "The Lord is my shepherd; I shall not want.",
            "Mukama ye musumba wange; siribaako kye njulira."),
        BibleVerse("psa", "Psalms", "Zabbuli", 23, 2,
            "He maketh me to lie down in green pastures: he leadeth me beside the still waters.",
            "Angalamiza mu ddundiro ery'omuddo omubisi: antwala awali amazzi agatereevu."),
        BibleVerse("psa", "Psalms", "Zabbuli", 23, 3,
            "He restoreth my soul: he leadeth me in the paths of righteousness for his name's sake.",
            "Azzamu emmeeme yange amaanyi: annuŋŋamya mu makubo ag'obutuukirivu olw'erinnya lye."),
        BibleVerse("psa", "Psalms", "Zabbuli", 23, 4,
            "Yea, though I walk through the valley of the shadow of death, I will fear no evil: for thou art with me.",
            "Era newaakubadde nga ntambulira mu kiwonvu eky'ekisiikirize eky'olumbe, siritya kabi konna; kubanga ggwe oli nange."),
        BibleVerse("pro", "Proverbs", "Engero", 3, 5,
            "Trust in the Lord with all thine heart; and lean not unto thine own understanding.",
            "Wesige Mukama n'omutima gwo gwonna, so teweesigama ku kutegeera kwo."),
        BibleVerse("pro", "Proverbs", "Engero", 3, 6,
            "In all thy ways acknowledge him, and he shall direct thy paths.",
            "Mu makubo go gonna mwatuule, naye anaaluŋŋamyanga ekkubo lyo."),
        BibleVerse("isa", "Isaiah", "Isaaya", 40, 31,
            "But they that wait upon the Lord shall renew their strength; they shall mount up with wings as eagles.",
            "Naye abo abalindirira Mukama balizzaamu amaanyi gaabwe; balyambuka n'ebiwaawaatiro ng'empungu."),
        BibleVerse("jhn", "John", "Yokaana", 1, 1,
            "In the beginning was the Word, and the Word was with God, and the Word was God.",
            "Mu lubereberye waaliwo Kigambo, Kigambo n'aba ne Katonda, era Kigambo yali Katonda."),
        BibleVerse("jhn", "John", "Yokaana", 3, 16,
            "For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life.",
            "Kubanga Katonda bwe yayagala ensi bw'ati, n'okuwaayo n'awaayo Omwana we eyazaalibwa omu yekka, buli muntu yenna amukkiriza aleme okubula, naye abeere n'obulamu obutaggwaawo."),
        BibleVerse("rom", "Romans", "Abaruumi", 8, 28,
            "And we know that all things work together for good to them that love God.",
            "Era tumanyi nga byonna bikolera wamu olw'obulungi eri abo abaagala Katonda."),
        BibleVerse("php", "Philippians", "Abafiripi", 4, 13,
            "I can do all things through Christ which strengtheneth me.",
            "Mpozzi byonna mu oyo ampa amaanyi.")
    )

    fun search(query: String, mode: BibleLangMode): List<BibleVerse> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return sampleVerses
        return sampleVerses.filter { v ->
            val matchBook = v.bookEnglish.lowercase().contains(q) || v.bookLuganda.lowercase().contains(q) || "${v.chapter}:${v.verse}".contains(q)
            val matchEn = (mode == BibleLangMode.BOTH || mode == BibleLangMode.ENGLISH) && v.english.lowercase().contains(q)
            val matchLg = (mode == BibleLangMode.BOTH || mode == BibleLangMode.LUGANDA) && v.luganda.lowercase().contains(q)
            matchBook || matchEn || matchLg
        }
    }
}
