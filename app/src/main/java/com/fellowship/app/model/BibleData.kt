package com.fellowship.app.model

import android.content.Context
import android.content.SharedPreferences
import com.fellowship.app.ui.theme.BibleLangMode
import org.json.JSONArray
import org.json.JSONObject

enum class BibleCategory(val label: String, val lugandaLabel: String, val oldTestament: Boolean) {
    LAW("Law", "Amateeka", true),
    HISTORY_OT("History", "Ebyafaayo", true),
    WISDOM("Poetry & Wisdom", "Amagezi n'Ebitontome", true),
    MAJOR_PROPHETS("Major Prophets", "Bannabbi Abakulu", true),
    MINOR_PROPHETS("Minor Prophets", "Bannabbi Abato", true),
    GOSPELS("Gospels", "Enjiri", false),
    HISTORY_NT("Church History", "Ebyafaayo by'Ekkanisa", false),
    PAUL_LETTERS("Paul's Letters", "Ebbaluwa za Pawulo", false),
    GENERAL_LETTERS("General Letters", "Ebbaluwa Ennaawa", false),
    PROPHECY("Prophecy", "Obunnabbi", false)
}

data class BibleBook(
    val id: String,
    val abbr: String,
    val english: String,
    val luganda: String,
    val chapters: Int,
    val oldTestament: Boolean,
    val category: BibleCategory
)

data class BibleVerse(
    val bookId: String,
    val bookEnglish: String,
    val bookLuganda: String,
    val chapter: Int,
    val verse: Int,
    val english: String,
    val luganda: String
) {
    val key: String get() = "$bookId:$chapter:$verse"

    fun reference(mode: BibleLangMode): String = when (mode) {
        BibleLangMode.ENGLISH -> "$bookEnglish $chapter:$verse"
        BibleLangMode.LUGANDA -> "$bookLuganda $chapter:$verse"
        BibleLangMode.BOTH -> "$bookEnglish / $bookLuganda $chapter:$verse"
    }

    fun formattedShareText(mode: BibleLangMode): String = when (mode) {
        BibleLangMode.ENGLISH -> "$bookEnglish $chapter:$verse\n\"$english\""
        BibleLangMode.LUGANDA -> "$bookLuganda $chapter:$verse\n\"$luganda\""
        BibleLangMode.BOTH -> "$bookEnglish / $bookLuganda $chapter:$verse\n\n\"$english\"\n\n\"$luganda\""
    }
}

enum class HighlightColor(val id: String, val label: String, val colorHex: Long) {
    GOLD("gold", "Gold", 0xFFF5B731),
    GREEN("green", "Green", 0xFF00D676),
    BLUE("blue", "Blue", 0xFF4BA3FF),
    RED("red", "Red", 0xFFFF5C5C);

    companion object {
        fun fromId(id: String?): HighlightColor? = entries.firstOrNull { it.id == id }
    }
}

object BibleData {
    val books = listOf(
        // Old Testament (39)
        BibleBook("gen", "Gen", "Genesis", "Olubereberye", 50, true, BibleCategory.LAW),
        BibleBook("exo", "Exo", "Exodus", "Okuva", 40, true, BibleCategory.LAW),
        BibleBook("lev", "Lev", "Leviticus", "Ebyabaleevi", 27, true, BibleCategory.LAW),
        BibleBook("num", "Num", "Numbers", "Okubala", 36, true, BibleCategory.LAW),
        BibleBook("deu", "Deu", "Deuteronomy", "Ekyamateeka", 34, true, BibleCategory.LAW),

        BibleBook("jos", "Jos", "Joshua", "Yoswa", 24, true, BibleCategory.HISTORY_OT),
        BibleBook("jdg", "Jdg", "Judges", "Ekyabalamuzi", 21, true, BibleCategory.HISTORY_OT),
        BibleBook("rut", "Rut", "Ruth", "Luusi", 4, true, BibleCategory.HISTORY_OT),
        BibleBook("1sa", "1Sa", "1 Samuel", "1 Samwiri", 31, true, BibleCategory.HISTORY_OT),
        BibleBook("2sa", "2Sa", "2 Samuel", "2 Samwiri", 24, true, BibleCategory.HISTORY_OT),
        BibleBook("1ki", "1Ki", "1 Kings", "1 Bassekabaka", 22, true, BibleCategory.HISTORY_OT),
        BibleBook("2ki", "2Ki", "2 Kings", "2 Bassekabaka", 25, true, BibleCategory.HISTORY_OT),
        BibleBook("1ch", "1Ch", "1 Chronicles", "1 Ebyomumirembe", 29, true, BibleCategory.HISTORY_OT),
        BibleBook("2ch", "2Ch", "2 Chronicles", "2 Ebyomumirembe", 36, true, BibleCategory.HISTORY_OT),
        BibleBook("ezr", "Ezr", "Ezra", "Ezera", 10, true, BibleCategory.HISTORY_OT),
        BibleBook("neh", "Neh", "Nehemiah", "Nekkemiya", 13, true, BibleCategory.HISTORY_OT),
        BibleBook("est", "Est", "Esther", "Eseza", 10, true, BibleCategory.HISTORY_OT),

        BibleBook("job", "Job", "Job", "Yobu", 42, true, BibleCategory.WISDOM),
        BibleBook("psa", "Psa", "Psalms", "Zabbuli", 150, true, BibleCategory.WISDOM),
        BibleBook("pro", "Pro", "Proverbs", "Engero", 31, true, BibleCategory.WISDOM),
        BibleBook("ecc", "Ecc", "Ecclesiastes", "Omubuulizi", 12, true, BibleCategory.WISDOM),
        BibleBook("sng", "Sng", "Song of Solomon", "Oluyimba lwa Sulemaani", 8, true, BibleCategory.WISDOM),

        BibleBook("isa", "Isa", "Isaiah", "Isaaya", 66, true, BibleCategory.MAJOR_PROPHETS),
        BibleBook("jer", "Jer", "Jeremiah", "Yeremiya", 52, true, BibleCategory.MAJOR_PROPHETS),
        BibleBook("lam", "Lam", "Lamentations", "Okukungubaga", 5, true, BibleCategory.MAJOR_PROPHETS),
        BibleBook("ezk", "Ezk", "Ezekiel", "Ezeekyeri", 48, true, BibleCategory.MAJOR_PROPHETS),
        BibleBook("dan", "Dan", "Daniel", "Danyeri", 12, true, BibleCategory.MAJOR_PROPHETS),

        BibleBook("hos", "Hos", "Hosea", "Koseya", 14, true, BibleCategory.MINOR_PROPHETS),
        BibleBook("jol", "Jol", "Joel", "Yoweeri", 3, true, BibleCategory.MINOR_PROPHETS),
        BibleBook("amo", "Amo", "Amos", "Amosi", 9, true, BibleCategory.MINOR_PROPHETS),
        BibleBook("oba", "Oba", "Obadiah", "Obadiya", 1, true, BibleCategory.MINOR_PROPHETS),
        BibleBook("jon", "Jon", "Jonah", "Yona", 4, true, BibleCategory.MINOR_PROPHETS),
        BibleBook("mic", "Mic", "Micah", "Mikka", 7, true, BibleCategory.MINOR_PROPHETS),
        BibleBook("nah", "Nah", "Nahum", "Nakumu", 3, true, BibleCategory.MINOR_PROPHETS),
        BibleBook("hab", "Hab", "Habakkuk", "Kaabakuuku", 3, true, BibleCategory.MINOR_PROPHETS),
        BibleBook("zep", "Zep", "Zephaniah", "Zeffaniya", 3, true, BibleCategory.MINOR_PROPHETS),
        BibleBook("hag", "Hag", "Haggai", "Kaggayi", 2, true, BibleCategory.MINOR_PROPHETS),
        BibleBook("zec", "Zec", "Zechariah", "Zekkaliya", 14, true, BibleCategory.MINOR_PROPHETS),
        BibleBook("mal", "Mal", "Malachi", "Malaki", 4, true, BibleCategory.MINOR_PROPHETS),

        // New Testament (27)
        BibleBook("mat", "Mat", "Matthew", "Matayo", 28, false, BibleCategory.GOSPELS),
        BibleBook("mrk", "Mrk", "Mark", "Makko", 16, false, BibleCategory.GOSPELS),
        BibleBook("luk", "Luk", "Luke", "Lukka", 24, false, BibleCategory.GOSPELS),
        BibleBook("jhn", "Jhn", "John", "Yokaana", 21, false, BibleCategory.GOSPELS),

        BibleBook("act", "Act", "Acts", "Ebikolwa by'Abatume", 28, false, BibleCategory.HISTORY_NT),

        BibleBook("rom", "Rom", "Romans", "Abaruumi", 16, false, BibleCategory.PAUL_LETTERS),
        BibleBook("1co", "1Co", "1 Corinthians", "1 Abakkolinso", 16, false, BibleCategory.PAUL_LETTERS),
        BibleBook("2co", "2Co", "2 Corinthians", "2 Abakkolinso", 13, false, BibleCategory.PAUL_LETTERS),
        BibleBook("gal", "Gal", "Galatians", "Abaggalatiya", 6, false, BibleCategory.PAUL_LETTERS),
        BibleBook("eph", "Eph", "Ephesians", "Abaefeso", 6, false, BibleCategory.PAUL_LETTERS),
        BibleBook("php", "Php", "Philippians", "Abafiripi", 4, false, BibleCategory.PAUL_LETTERS),
        BibleBook("col", "Col", "Colossians", "Abakkolosaayi", 4, false, BibleCategory.PAUL_LETTERS),
        BibleBook("1th", "1Th", "1 Thessalonians", "1 Abasessaloniika", 5, false, BibleCategory.PAUL_LETTERS),
        BibleBook("2th", "2Th", "2 Thessalonians", "2 Abasessaloniika", 3, false, BibleCategory.PAUL_LETTERS),
        BibleBook("1ti", "1Ti", "1 Timothy", "1 Timoseewo", 6, false, BibleCategory.PAUL_LETTERS),
        BibleBook("2ti", "2Ti", "2 Timothy", "2 Timoseewo", 4, false, BibleCategory.PAUL_LETTERS),
        BibleBook("tit", "Tit", "Titus", "Tito", 3, false, BibleCategory.PAUL_LETTERS),
        BibleBook("phm", "Phm", "Philemon", "Firemooni", 1, false, BibleCategory.PAUL_LETTERS),

        BibleBook("heb", "Heb", "Hebrews", "Abaebbulaniya", 13, false, BibleCategory.GENERAL_LETTERS),
        BibleBook("jas", "Jas", "James", "Yakobo", 5, false, BibleCategory.GENERAL_LETTERS),
        BibleBook("1pe", "1Pe", "1 Peter", "1 Peetero", 5, false, BibleCategory.GENERAL_LETTERS),
        BibleBook("2pe", "2Pe", "2 Peter", "2 Peetero", 3, false, BibleCategory.GENERAL_LETTERS),
        BibleBook("1jn", "1Jn", "1 John", "1 Yokaana", 5, false, BibleCategory.GENERAL_LETTERS),
        BibleBook("2jn", "2Jn", "2 John", "2 Yokaana", 1, false, BibleCategory.GENERAL_LETTERS),
        BibleBook("3jn", "3Jn", "3 John", "3 Yokaana", 1, false, BibleCategory.GENERAL_LETTERS),
        BibleBook("jud", "Jud", "Jude", "Yuda", 1, false, BibleCategory.GENERAL_LETTERS),

        BibleBook("rev", "Rev", "Revelation", "Okubikkulirwa", 22, false, BibleCategory.PROPHECY)
    )

    private val builtInVerses = listOf(
        // Genesis 1:1-5
        BibleVerse("gen", "Genesis", "Olubereberye", 1, 1,
            "In the beginning God created the heaven and the earth.",
            "Ku lubereberye Katonda yatonda eggulu n'ensi."),
        BibleVerse("gen", "Genesis", "Olubereberye", 1, 2,
            "And the earth was without form, and void; and darkness was upon the face of the deep. And the Spirit of God moved upon the face of the waters.",
            "Ensi yali njereere nga terina kifaananyi; n'ekizikiza kyali ku ngulu w'obuziba. Omwoyo wa Katonda n'aba ng'abikkirira ku mazzi."),
        BibleVerse("gen", "Genesis", "Olubereberye", 1, 3,
            "And God said, Let there be light: and there was light.",
            "Katonda n'agamba nti, Wabeewo omusana: omusana ne gubaawo."),
        BibleVerse("gen", "Genesis", "Olubereberye", 1, 4,
            "And God saw the light, that it was good: and God divided the light from the darkness.",
            "Katonda n'alaba omusana nga mulungi: Katonda n'ayawula omusana mu kizikiza."),
        BibleVerse("gen", "Genesis", "Olubereberye", 1, 5,
            "And God called the light Day, and the darkness he called Night. And the evening and the morning were the first day.",
            "Omusana Katonda n'aguyita Emisana, n'ekizikiza n'akiyita Ekiro. Ne buba akawungeezi, ne buba enkya, olwo lwe lunaku olw'olubereberye."),

        // Psalms 23 (complete)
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
            "Yea, though I walk through the valley of the shadow of death, I will fear no evil: for thou art with me; thy rod and thy staff they comfort me.",
            "Era newaakubadde nga ntambulira mu kiwonvu eky'ekisiikirize eky'olumbe, siritya kabi konna; kubanga ggwe oli nange: omuggo gwo n'olusimbo lwo bye binzizaamu amaanyi."),
        BibleVerse("psa", "Psalms", "Zabbuli", 23, 5,
            "Thou preparest a table before me in the presence of mine enemies: thou anointest my head with oil; my cup runneth over.",
            "Onteekerateekera emmeeza mu maaso g'abalabe bange: onsiigako amafuta ku mutwe gwange; ekikompe kyange kiyitirira."),
        BibleVerse("psa", "Psalms", "Zabbuli", 23, 6,
            "Surely goodness and mercy shall follow me all the days of my life: and I will dwell in the house of the Lord for ever.",
            "Mazima obulungi n'ekisa binangobereranga ennaku zonna ez'obulamu bwange: nange nnaabeeranga mu nnyumba ya Mukama emirembe gyonna."),

        // Psalms 91:1-4
        BibleVerse("psa", "Psalms", "Zabbuli", 91, 1,
            "He that dwelleth in the secret place of the most High shall abide under the shadow of the Almighty.",
            "Oyo abeera mu kifo eky'ekyama ekya Ali waggulu ennyo anaabeeranga wansi w'ekisiikirize ky'Omuyinza w'ebintu byonna."),
        BibleVerse("psa", "Psalms", "Zabbuli", 91, 2,
            "I will say of the Lord, He is my refuge and my fortress: my God; in him will I trust.",
            "Nnaayogeranga ku Mukama nti, Ye buddukiro bwange n'ekigo kyange; Katonda wange gwe nneesiga."),
        BibleVerse("psa", "Psalms", "Zabbuli", 91, 3,
            "Surely he shall deliver thee from the snare of the fowler, and from the noisome pestilence.",
            "Kubanga oyo alikuggya mu mutego gw'omutegi w'ennyonyi, ne mu ndwadde ezitta."),
        BibleVerse("psa", "Psalms", "Zabbuli", 91, 4,
            "He shall cover thee with his feathers, and under his wings shalt thou trust: his truth shall be thy shield and buckler.",
            "Alikubikka n'ebyoya bye, era wansi w'ebiwaawaatiro bye mw'oliddukiranga: amazima ge ye ngabo yo era ekigo kyo."),

        // Proverbs 3:1-6
        BibleVerse("pro", "Proverbs", "Engero", 3, 1,
            "My son, forget not my law; but let thine heart keep my commandments:",
            "Mwana wange, teweerabiranga mateeka gange; naye omutima gwo gukuumenga ebiragiro byange:"),
        BibleVerse("pro", "Proverbs", "Engero", 3, 2,
            "For length of days, and long life, and peace, shall they add to thee.",
            "Kubanga binaakwongeranga obuwangaazi, n'emyaka gy'obulamu, n'emirembe."),
        BibleVerse("pro", "Proverbs", "Engero", 3, 3,
            "Let not mercy and truth forsake thee: bind them about thy neck; write them upon the table of thine heart:",
            "Ekisa n'amazima bireme okukuleka: bisibire mu bulago bwo; biwandiike ku kipande ky'omutima gwo:"),
        BibleVerse("pro", "Proverbs", "Engero", 3, 4,
            "So shalt thou find favour and good understanding in the sight of God and man.",
            "Bw'otyo bw'olifuna ekisa n'okutegeera okulungi mu maaso ga Katonda n'ag'abantu."),
        BibleVerse("pro", "Proverbs", "Engero", 3, 5,
            "Trust in the Lord with all thine heart; and lean not unto thine own understanding.",
            "Wesige Mukama n'omutima gwo gwonna, so teweesigama ku kutegeera kwo."),
        BibleVerse("pro", "Proverbs", "Engero", 3, 6,
            "In all thy ways acknowledge him, and he shall direct thy paths.",
            "Mu makubo go gonna mwatuule, naye anaaluŋŋamyanga ekkubo lyo."),

        // Isaiah 40:28-31
        BibleVerse("isa", "Isaiah", "Isaaya", 40, 28,
            "Hast thou not known? hast thou not heard, that the everlasting God, the Lord, the Creator of the ends of the earth, fainteth not, neither is weary?",
            "Tomanyi? Towuliranga? Katonda owa emirembe n'emirembe, Mukama, Omutonzi w'enkomerero z'ensi, taziyira so takoowa."),
        BibleVerse("isa", "Isaiah", "Isaaya", 40, 29,
            "He giveth power to the faint; and to them that have no might he increaseth strength.",
            "Awa amaanyi oyo azirika; n'oyo atalina maanyi amwongera amaanyi."),
        BibleVerse("isa", "Isaiah", "Isaaya", 40, 30,
            "Even the youths shall faint and be weary, and the young men shall utterly fall:",
            "N'abavubuka balizirika ne bakoowa, n'abalenga baligwa ddala:"),
        BibleVerse("isa", "Isaiah", "Isaaya", 40, 31,
            "But they that wait upon the Lord shall renew their strength; they shall mount up with wings as eagles; they shall run, and not be weary; and they shall walk, and not faint.",
            "Naye abo abalindirira Mukama balizzaamu amaanyi gaabwe; balyambuka n'ebiwaawaatiro ng'empungu; balidduka ne batakoowa; balitambula ne batazirika."),

        // Matthew 5:1-9 (Beatitudes)
        BibleVerse("mat", "Matthew", "Matayo", 5, 1,
            "And seeing the multitudes, he went up into a mountain: and when he was set, his disciples came unto him:",
            "Awo bwe yalaba ebibiina, n'ayambuka ku lusozi: bwe yamala okutuula, abayigirizwa be ne bajja gy'ali:"),
        BibleVerse("mat", "Matthew", "Matayo", 5, 2,
            "And he opened his mouth, and taught them, saying,",
            "N'ayasamya akamwa ke, n'abayigiriza ng'agamba nti,"),
        BibleVerse("mat", "Matthew", "Matayo", 5, 3,
            "Blessed are the poor in spirit: for theirs is the kingdom of heaven.",
            "Balina omukisa abaavu mu mwoyo: kubanga obwakabaka obw'omu ggulu bwe bwabwe."),
        BibleVerse("mat", "Matthew", "Matayo", 5, 4,
            "Blessed are they that mourn: for they shall be comforted.",
            "Balina omukisa abakungubaga: kubanga balisanyusibwa."),
        BibleVerse("mat", "Matthew", "Matayo", 5, 5,
            "Blessed are the meek: for they shall inherit the earth.",
            "Balina omukisa abateefu: kubanga balisikira ensi."),
        BibleVerse("mat", "Matthew", "Matayo", 5, 6,
            "Blessed are they which do hunger and thirst after righteousness: for they shall be filled.",
            "Balina omukisa abalumwa enjala n'ennyonta olw'obutuukirivu: kubanga balikkuta."),
        BibleVerse("mat", "Matthew", "Matayo", 5, 7,
            "Blessed are the merciful: for they shall obtain mercy.",
            "Balina omukisa ab'ekisa: kubanga balisaasirwa."),
        BibleVerse("mat", "Matthew", "Matayo", 5, 8,
            "Blessed are the pure in heart: for they shall see God.",
            "Balina omukisa ab'omutima omulongoofu: kubanga baliraba Katonda."),
        BibleVerse("mat", "Matthew", "Matayo", 5, 9,
            "Blessed are the peacemakers: for they shall be called the children of God.",
            "Balina omukisa abaleeta emirembe: kubanga baliyitibwa baana ba Katonda."),

        // Matthew 6:9-13 (Lord's Prayer)
        BibleVerse("mat", "Matthew", "Matayo", 6, 9,
            "After this manner therefore pray ye: Our Father which art in heaven, Hallowed be thy name.",
            "Kale mmwe musabenga bwe muti nti, Kitaffe ali mu ggulu, Erinnya lyo litukuzibwe."),
        BibleVerse("mat", "Matthew", "Matayo", 6, 10,
            "Thy kingdom come. Thy will be done in earth, as it is in heaven.",
            "Obwakabaka bwo bujje. By'oyagala bikolebwe mu nsi nga bwe bikolebwa mu ggulu."),
        BibleVerse("mat", "Matthew", "Matayo", 6, 11,
            "Give us this day our daily bread.",
            "Otuwe leero emmere yaffe eya buli lunaku."),
        BibleVerse("mat", "Matthew", "Matayo", 6, 12,
            "And forgive us our debts, as we forgive our debtors.",
            "Otusonyiwe amabanja gaffe, nga naffe bwe tusonyiwa abatwewolako."),
        BibleVerse("mat", "Matthew", "Matayo", 6, 13,
            "And lead us not into temptation, but deliver us from evil: For thine is the kingdom, and the power, and the glory, for ever. Amen.",
            "Era totutwala mu kukemebwa, naye otulokole eri omubi: Kubanga obwakabaka, n'obuyinza, n'ekitiibwa bye bibyo emirembe gyonna. Amiina."),

        // John 1:1-5
        BibleVerse("jhn", "John", "Yokaana", 1, 1,
            "In the beginning was the Word, and the Word was with God, and the Word was God.",
            "Mu lubereberye waaliwo Kigambo, Kigambo n'aba ne Katonda, era Kigambo yali Katonda."),
        BibleVerse("jhn", "John", "Yokaana", 1, 2,
            "The same was in the beginning with God.",
            "Oyo mu lubereberye yali ne Katonda."),
        BibleVerse("jhn", "John", "Yokaana", 1, 3,
            "All things were made by him; and without him was not any thing made that was made.",
            "Ebintu byonna byakolebwa ye; so awatali ye tewaali kintu na kimu ekyakolebwa ku ebyo ebyakolebwa."),
        BibleVerse("jhn", "John", "Yokaana", 1, 4,
            "In him was life; and the life was the light of men.",
            "Mu ye mwalimu obulamu; n'obulamu bwali gwe musana gw'abantu."),
        BibleVerse("jhn", "John", "Yokaana", 1, 5,
            "And the light shineth in darkness; and the darkness comprehended it not.",
            "N'omusana gwaka mu kizikiza; n'ekizikiza tekwaguyinza."),

        // John 3:16-18
        BibleVerse("jhn", "John", "Yokaana", 3, 16,
            "For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life.",
            "Kubanga Katonda bwe yayagala ensi bw'ati, n'okuwaayo n'awaayo Omwana we eyazaalibwa omu yekka, buli muntu yenna amukkiriza aleme okubula, naye abeere n'obulamu obutaggwaawo."),
        BibleVerse("jhn", "John", "Yokaana", 3, 17,
            "For God sent not his Son into the world to condemn the world; but that the world through him might be saved.",
            "Kubanga Katonda teyatuma Mwana we mu nsi okusalira ensi omusango; naye ensi erokolebwe ku bw'oyo."),
        BibleVerse("jhn", "John", "Yokaana", 3, 18,
            "He that believeth on him is not condemned: but he that believeth not is condemned already.",
            "Amukkiriza tasalirwa musango: atamukkiriza amaze okusalirwa omusango."),

        // John 14:1-6
        BibleVerse("jhn", "John", "Yokaana", 14, 1,
            "Let not your heart be troubled: ye believe in God, believe also in me.",
            "Emitima gyammwe gireme okweraliikirira: mukkiriza Katonda, era nange munzikirize."),
        BibleVerse("jhn", "John", "Yokaana", 14, 2,
            "In my Father's house are many mansions: if it were not so, I would have told you. I go to prepare a place for you.",
            "Mu nnyumba ya Kitange mulimu ebisulo bingi: singa tekiri bwe kityo, nandibabuulidde; kubanga ŋŋenda okubateekerateekera ekifo."),
        BibleVerse("jhn", "John", "Yokaana", 14, 3,
            "And if I go and prepare a place for you, I will come again, and receive you unto myself; that where I am, there ye may be also.",
            "Era bwe ndigenda ne mbateekerateekera ekifo, ndikomawo nate ne mbatwala gye ndi; nammwe mubeerenga gye ndi."),
        BibleVerse("jhn", "John", "Yokaana", 14, 6,
            "Jesus saith unto him, I am the way, the truth, and the life: no man cometh unto the Father, but by me.",
            "Yesu n'amugamba nti, Nze kkubo, n'amazima, n'obulamu: tewali ajja eri Kitange wabula ng'ayita mu nze."),

        // Romans 8:28, 31, 38-39
        BibleVerse("rom", "Romans", "Abaruumi", 8, 28,
            "And we know that all things work together for good to them that love God, to them who are the called according to his purpose.",
            "Era tumanyi nga byonna bikolera wamu olw'obulungi eri abo abaagala Katonda, be bayitibwa nga bwe yateesa."),
        BibleVerse("rom", "Romans", "Abaruumi", 8, 31,
            "What shall we then say to these things? If God be for us, who can be against us?",
            "Kale tunaayogera tutya ku bigambo bino? Katonda bw'aba ku lwaffe, ani alituziyiza?"),
        BibleVerse("rom", "Romans", "Abaruumi", 8, 38,
            "For I am persuaded, that neither death, nor life, nor angels, nor principalities, nor powers, nor things present, nor things to come,",
            "Kubanga mmanyi ddala nga newaakubadde okufa, newaakubadde obulamu, newaakubadde bamalayika, newaakubadde abafuzi, newaakubadde ebya kaakano, newaakubadde ebijja,"),
        BibleVerse("rom", "Romans", "Abaruumi", 8, 39,
            "Nor height, nor depth, nor any other creature, shall be able to separate us from the love of God, which is in Christ Jesus our Lord.",
            "Newaakubadde obugulumivu, newaakubadde obuziba, newaakubadde ekitonde ekirala kyonna, tebiriyinza kutwawukanya ku kwagala kwa Katonda okuli mu Kristo Yesu Mukama waffe."),

        // 1 Corinthians 13:4-7
        BibleVerse("1co", "1 Corinthians", "1 Abakkolinso", 13, 4,
            "Charity suffereth long, and is kind; charity envieth not; charity vaunteth not itself, is not puffed up,",
            "Okwagala kugumiikiriza, kulina ekisa; okwagala tekuba na buggya; okwagala tekwekulumbaza, tekwegulumiza,"),
        BibleVerse("1co", "1 Corinthians", "1 Abakkolinso", 13, 5,
            "Doth not behave itself unseemly, seeketh not her own, is not easily provoked, thinketh no evil;",
            "Tekukola bitasaana, tekunoonya byakwo, tekusunguwala, tekubalirira bubi;"),
        BibleVerse("1co", "1 Corinthians", "1 Abakkolinso", 13, 6,
            "Rejoiceth not in iniquity, but rejoiceth in the truth;",
            "Tekusanyukira butali butuukirivu, naye kusanyukira wamu n'amazima;"),
        BibleVerse("1co", "1 Corinthians", "1 Abakkolinso", 13, 7,
            "Beareth all things, believeth all things, hopeth all things, endureth all things.",
            "Kugumiikiriza byonna, kukkiriza byonna, kusuubira byonna, kwekaliriza byonna."),

        // Galatians 5:22-23
        BibleVerse("gal", "Galatians", "Abaggalatiya", 5, 22,
            "But the fruit of the Spirit is love, joy, peace, longsuffering, gentleness, goodness, faith,",
            "Naye ebibala eby'Omwoyo kwe kwagala, okusanyuka, emirembe, okugumiikiriza, ekisa, obulungi, okukkiriza,"),
        BibleVerse("gal", "Galatians", "Abaggalatiya", 5, 23,
            "Meekness, temperance: against such there is no law.",
            "Obuteefu, okwegendereza: ebiri ng'ebyo tewali tteeka eribiziyiza."),

        // Ephesians 6:10-11
        BibleVerse("eph", "Ephesians", "Abaefeso", 6, 10,
            "Finally, my brethren, be strong in the Lord, and in the power of his might.",
            "Eky'enkomerero, ab'oluganda, mubeerenga n'amaanyi mu Mukama ne mu maanyi g'obuyinza bwe."),
        BibleVerse("eph", "Ephesians", "Abaefeso", 6, 11,
            "Put on the whole armour of God, that ye may be able to stand against the wiles of the devil.",
            "Mwambalenga eby'okulwanyisa byonna ebya Katonda, mulyoke muyinze okuyimirira eri enkwe z'omulabe."),

        // Philippians 4:6-8, 13
        BibleVerse("php", "Philippians", "Abafiripi", 4, 6,
            "Be careful for nothing; but in every thing by prayer and supplication with thanksgiving let your requests be made known unto God.",
            "Temweraliikiriranga kintu kyonna; naye mu buli kigambo mu kusaba ne mu kwegayirira wamu n'okwebaza bye musaba bimanyisibwenga eri Katonda."),
        BibleVerse("php", "Philippians", "Abafiripi", 4, 7,
            "And the peace of God, which passeth all understanding, shall keep your hearts and minds through Christ Jesus.",
            "N'emirembe gya Katonda egisinga okutegeera kwonna ginaakuumanga emitima gyammwe n'ebirowoozo byammwe mu Kristo Yesu."),
        BibleVerse("php", "Philippians", "Abafiripi", 4, 8,
            "Finally, brethren, whatsoever things are true, whatsoever things are honest, whatsoever things are just, whatsoever things are pure, whatsoever things are lovely, whatsoever things are of good report; think on these things.",
            "Eky'enkomerero, ab'oluganda, eby'amazima byonna, eby'ekitiibwa byonna, eby'obutuukirivu byonna, ebirongoofu byonna, ebyagalibwa byonna, eby'ettendo eddungi byonna; mulowoozenga ebyo."),
        BibleVerse("php", "Philippians", "Abafiripi", 4, 13,
            "I can do all things through Christ which strengtheneth me.",
            "Mpozzi byonna mu oyo ampa amaanyi."),

        // Hebrews 11:1-3
        BibleVerse("heb", "Hebrews", "Abaebbulaniya", 11, 1,
            "Now faith is the substance of things hoped for, the evidence of things not seen.",
            "Naye okukkiriza kwe kunywezebwa kw'ebyo ebiri mu ssuubi, kwe kumanya ddala ebyo ebitalabika."),
        BibleVerse("heb", "Hebrews", "Abaebbulaniya", 11, 3,
            "Through faith we understand that the worlds were framed by the word of God.",
            "Mu kukkiriza tutegeera ng'ensi zonna zaatondebwa n'ekigambo kya Katonda."),

        // James 1:2-5
        BibleVerse("jas", "James", "Yakobo", 1, 2,
            "My brethren, count it all joy when ye fall into divers temptations;",
            "Baganda bange, mumanye nga kye ssanyu lyereere bwe mugwanga mu kukemebwa okwa buli ngeri;"),
        BibleVerse("jas", "James", "Yakobo", 1, 5,
            "If any of you lack wisdom, let him ask of God, that giveth to all men liberally, and upbraideth not; and it shall be given him.",
            "Naye oba nga waliwo omuntu mu mmwe abula amagezi, asabenga Katonda awa bonna ekisa so takayuka; naye anaagaweebwanga."),

        // Revelation 21:1-4
        BibleVerse("rev", "Revelation", "Okubikkulirwa", 21, 1,
            "And I saw a new heaven and a new earth: for the first heaven and the first earth were passed away; and there was no more sea.",
            "Ne ndaba eggulu eriggya n'ensi empya: kubanga eggulu ery'olubereberye n'ensi ey'olubereberye byali biweddewo; n'ennyanja teyaliwo nate."),
        BibleVerse("rev", "Revelation", "Okubikkulirwa", 21, 4,
            "And God shall wipe away all tears from their eyes; and there shall be no more death, neither sorrow, nor crying, neither shall there be any more pain.",
            "Naye alisangula amaziga gonna mu maaso gaabwe; so okufa tekulibaawo nate; newaakubadde ennaku, newaakubadde okukaaba, newaakubadde obulumi, tebiribaawo nate.")
    )

    @Volatile
    private var loadedFromAssets = false

    @Volatile
    private var allVerses: List<BibleVerse> = builtInVerses

    val sampleVerses: List<BibleVerse> get() = allVerses

    fun bookById(id: String): BibleBook? = books.firstOrNull { it.id == id }

    fun chapterVerses(bookId: String, chapter: Int): List<BibleVerse> =
        allVerses.filter { it.bookId == bookId && it.chapter == chapter }.sortedBy { it.verse }

    fun availableChaptersForBook(bookId: String): Set<Int> =
        allVerses.filter { it.bookId == bookId }.map { it.chapter }.toSet()

    fun verseByKey(key: String): BibleVerse? {
        val parts = key.split(":")
        if (parts.size != 3) return null
        val ch = parts[1].toIntOrNull() ?: return null
        val vs = parts[2].toIntOrNull() ?: return null
        return allVerses.firstOrNull { it.bookId == parts[0] && it.chapter == ch && it.verse == vs }
    }

    /**
     * Optional offline full-Bible loader.
     * Drop JSON array files into app/src/main/assets/bible/bible.json with objects:
     * { "bookId": "gen", "chapter": 1, "verse": 1, "en": "...", "lg": "..." }
     */
    fun loadFromAssetsIfPresent(context: Context) {
        if (loadedFromAssets) return
        loadedFromAssets = true
        runCatching {
            val raw = context.assets.open("bible/bible.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(raw)
            val parsed = ArrayList<BibleVerse>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val bookId = obj.getString("bookId").lowercase()
                val book = bookById(bookId) ?: continue
                parsed.add(
                    BibleVerse(
                        bookId = book.id,
                        bookEnglish = book.english,
                        bookLuganda = book.luganda,
                        chapter = obj.getInt("chapter"),
                        verse = obj.getInt("verse"),
                        english = obj.optString("en", ""),
                        luganda = obj.optString("lg", "")
                    )
                )
            }
            if (parsed.isNotEmpty()) {
                allVerses = parsed
            }
        }
    }

    fun search(query: String, mode: BibleLangMode): List<BibleVerse> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return allVerses
        return allVerses.filter { v ->
            val ref = "${v.bookEnglish} ${v.chapter}:${v.verse}".lowercase()
            val refLg = "${v.bookLuganda} ${v.chapter}:${v.verse}".lowercase()
            val matchBook = ref.contains(q) || refLg.contains(q) ||
                v.bookEnglish.lowercase().contains(q) ||
                v.bookLuganda.lowercase().contains(q) ||
                "${v.chapter}:${v.verse}".contains(q)
            val matchEn = (mode == BibleLangMode.BOTH || mode == BibleLangMode.ENGLISH) && v.english.lowercase().contains(q)
            val matchLg = (mode == BibleLangMode.BOTH || mode == BibleLangMode.LUGANDA) && v.luganda.lowercase().contains(q)
            matchBook || matchEn || matchLg
        }
    }
}

class BibleStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("fellowship_bible_store", Context.MODE_PRIVATE)

    var lastBookId: String
        get() = prefs.getString("last_book_id", "psa") ?: "psa"
        set(value) = prefs.edit().putString("last_book_id", value).apply()

    var lastChapter: Int
        get() = prefs.getInt("last_chapter", 23).coerceAtLeast(1)
        set(value) = prefs.edit().putInt("last_chapter", value.coerceAtLeast(1)).apply()

    var fontSizeSp: Float
        get() = prefs.getFloat("font_size_sp", 16f).coerceIn(13f, 24f)
        set(value) = prefs.edit().putFloat("font_size_sp", value.coerceIn(13f, 24f)).apply()

    fun getBookmarks(): Set<String> =
        prefs.getStringSet("bookmarks", emptySet())?.toSet() ?: emptySet()

    fun toggleBookmark(key: String): Set<String> {
        val next = getBookmarks().toMutableSet()
        if (!next.add(key)) next.remove(key)
        prefs.edit().putStringSet("bookmarks", next).apply()
        return next
    }

    fun getHighlights(): Map<String, String> {
        val raw = prefs.getString("highlights_json", "{}") ?: "{}"
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, obj.getString(k)) }
            }
        }.getOrDefault(emptyMap())
    }

    fun setHighlight(key: String, colorId: String?): Map<String, String> {
        val next = getHighlights().toMutableMap()
        if (colorId == null) next.remove(key) else next[key] = colorId
        val obj = JSONObject()
        next.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("highlights_json", obj.toString()).apply()
        return next
    }

    fun getNotes(): Map<String, String> {
        val raw = prefs.getString("notes_json", "{}") ?: "{}"
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, obj.getString(k)) }
            }
        }.getOrDefault(emptyMap())
    }

    fun setNote(key: String, text: String): Map<String, String> {
        val next = getNotes().toMutableMap()
        val trimmed = text.trim()
        if (trimmed.isEmpty()) next.remove(key) else next[key] = trimmed
        val obj = JSONObject()
        next.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("notes_json", obj.toString()).apply()
        return next
    }

    fun getRecentChapters(): List<Pair<String, Int>> {
        val raw = prefs.getString("recent_chapters", "psa:23,jhn:3,pro:3") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(",").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val ch = parts[1].toIntOrNull() ?: return@mapNotNull null
                parts[0] to ch
            } else null
        }
    }

    fun recordRecent(bookId: String, chapter: Int): List<Pair<String, Int>> {
        lastBookId = bookId
        lastChapter = chapter
        val current = getRecentChapters().filterNot { it.first == bookId && it.second == chapter }
        val updated = (listOf(bookId to chapter) + current).take(8)
        prefs.edit().putString("recent_chapters", updated.joinToString(",") { "${it.first}:${it.second}" }).apply()
        return updated
    }
}
