package com.privateagent.private_agent.services

import java.util.Calendar

private val WORD_TOKEN_REGEX = Regex("[a-zA-Z']+")
private val DECIMAL_NUMBER_REGEX = Regex("(\\d+)\\.(\\d+)")
private val TIME_24H_REGEX = Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b")
private val PARENS_REGEX = Regex("[()\\[\\]{}]")
private val SLASH_BETWEEN_WORDS_REGEX = Regex("(?<=[\\p{L}\\d])\\s*/\\s*(?=[\\p{L}\\d])")

private val SWAHILI_STRONG_MARKERS = setOf(
    "habari", "hujambo", "sijambo", "hamjambo", "hatujambo", "shikamoo", "marahaba",
    "mambo", "vipi", "poa", "safi", "asante", "ahsante", "nashukuru", "tafadhali",
    "karibu", "karibuni", "samahani", "naomba", "nina", "ninataka", "nataka", "unaweza",
    "naweza", "nijulishe", "niambie", "nisaidie", "onyesha", "eleza", "elezea", "fafanua",
    "soma", "tizama", "angalia", "tazama", "washa", "zima", "fungua", "funga", "ongeza",
    "punguza", "futa", "kumbuka", "skrini", "kamera", "tochi", "betri", "chaji", "ishara",
    "mkono", "vidole", "picha", "maandishi", "sauti", "swahili", "kiswahili", "ndiyo",
    "ndio", "hapana", "sawa", "basi", "lakini", "kwamba", "sababu", "kwa", "katika",
    "kwenye", "hii", "hizi", "hiyo", "hizo", "hapa", "pale", "sana", "kabisa", "kidogo",
    "mimi", "wewe", "yeye", "sisi", "nyinyi", "wao", "yangu", "yako", "yake",
    "wangu", "wako", "langu", "lako", "changu", "chako", "vitu", "kitu", "hali",
    "simu", "leo", "kesho", "jana", "sasa", "baadaye", "asubuhi", "mchana",
    "jioni", "usiku", "rafiki", "mkuu", "bwana", "dada", "kaka", "kazi", "tatizo",
    "jibu", "swali", "maana", "nini", "wapi", "lini", "nani", "gani", "kiasi",
    "nyingi", "chache", "bora", "nzuri", "kubwa", "ndogo", "haraka", "polepole",
    "hakuna", "kuna", "iko", "viko", "ziko", "amefanya", "inafanya", "inaonekana",
    "naona", "unakiona", "unaona", "kimeandikwa", "imeandikwa", "tuko", "nipo", "upo",
    "rudia", "nyamaza", "tulia", "acha", "saa", "ngapi", "tarehe", "hewa", "tafuta",
    "andika", "tuma", "piga", "chukua", "weka", "badilisha", "maelezo", "msaada",
    "nzima", "vyema", "vizuri", "pole", "hongera", "shaka", "sijui", "najua",
    "unaelewa", "ninaelewa", "sijaelewa", "usijali", "tuongee", "ongea", "sema",
    "sikiliza", "unajisikia", "salama", "kwaheri", "baada", "kabla", "wakati"
)

fun looksLikeSwahili(text: String): Boolean {
    if (text.isBlank()) return false
    val tokens = WORD_TOKEN_REGEX.findAll(text.lowercase())
        .map { it.value }
        .toList()
    if (tokens.isEmpty()) return false
    var hits = 0
    for (token in tokens) {
        if (token in SWAHILI_STRONG_MARKERS) {
            hits++
            if (hits >= 2 || (tokens.size <= 3 && hits >= 1)) return true
        }
    }
    return false
}

/**
 * Prepares Kiswahili text so both neural Gemini TTS and on-device Android TTS speak
 * smoothly with authentic Swahili phrasing instead of stumbling over abbreviations,
 * symbols, decimals, or technical units.
 */
fun normalizeSwahiliForSpeech(input: String): String {
    var s = input
    // Common Kiswahili abbreviations
    s = s.replace(Regex("\\bk\\.m\\.", RegexOption.IGNORE_CASE), "kwa mfano")
        .replace(Regex("\\bn\\.k\\.", RegexOption.IGNORE_CASE), "na kadhalika")
        .replace(Regex("\\bDkt\\.", RegexOption.IGNORE_CASE), "Daktari")
        .replace(Regex("\\bBw\\.", RegexOption.IGNORE_CASE), "Bwana")
        .replace(Regex("\\bBi\\.", RegexOption.IGNORE_CASE), "Bibi")
        .replace(Regex("\\bMhe\\.", RegexOption.IGNORE_CASE), "Mheshimiwa")
        .replace(Regex("\\bS\\.L\\.P\\.", RegexOption.IGNORE_CASE), "sanduku la posta")
        .replace(Regex("\\bProf\\.", RegexOption.IGNORE_CASE), "Profesa")
        .replace(Regex("\\bvs\\.", RegexOption.IGNORE_CASE), "dhidi ya")
        .replace(Regex("\\be\\.g\\.", RegexOption.IGNORE_CASE), "kwa mfano")
        .replace(Regex("\\bi\\.e\\.", RegexOption.IGNORE_CASE), "yaani")
    // Currencies & units
    s = s.replace(Regex("\\b(?:TSh|TZS)\\s*"), "shilingi za Tanzania ")
        .replace(Regex("\\b(?:KSh|KES)\\s*"), "shilingi za Kenya ")
        .replace(Regex("\\b(?:USh|UGX)\\s*"), "shilingi za Uganda ")
        .replace("$", " dola ")
        .replace("€", " yuro ")
        .replace("£", " pauni ")
        .replace("%", " asilimia ")
        .replace("°C", " nyuzi joto selsiasi ")
        .replace("°F", " nyuzi joto fahrenheiti ")
        .replace("°", " nyuzi ")
        .replace(Regex("\\bkm/h\\b", RegexOption.IGNORE_CASE), "kilomita kwa saa")
        .replace(Regex("\\bkm\\b", RegexOption.IGNORE_CASE), "kilomita")
        .replace(Regex("\\bmAh\\b"), "miliampea saa")
        .replace(Regex("\\bGHz\\b", RegexOption.IGNORE_CASE), "gigahazi")
        .replace(Regex("\\bGB\\b"), "gigabaiti")
        .replace(Regex("\\bMB\\b"), "megabaiti")
        .replace(Regex("\\bKB\\b"), "kilobaiti")
        .replace(Regex("\\bRAM\\b"), "kumbukumbu ya RAM")
        .replace(Regex("\\bAC Fast Charge\\b", RegexOption.IGNORE_CASE), "chaji ya haraka ya umeme")
        .replace(Regex("\\bWireless Coil\\b", RegexOption.IGNORE_CASE), "chaji isiyo na waya")
        .replace(Regex("\\bUSB\\b"), "chaji ya waya")
    // Natural spoken clock times (e.g. 14:30 -> saa nane na nusu)
    s = TIME_24H_REGEX.replace(s) { m ->
        val h24 = m.groupValues[1].toIntOrNull() ?: return@replace m.value
        val min = m.groupValues[2].toIntOrNull() ?: return@replace m.value
        formatSwahiliTime(h24, min)
    }
    // Decimal numbers (e.g. 37.5 -> 37 nukta 5)
    s = DECIMAL_NUMBER_REGEX.replace(s) { "${it.groupValues[1]} nukta ${it.groupValues[2]}" }
    // Connectors & punctuation cleanup for smooth breathing pauses
    s = s.replace("&", " na ")
        .replace("+", " jumlisha ")
        .replace("=", " ni sawa na ")
        .replace("•", ", ")
        .replace("—", ", ")
        .replace("–", ", ")
        .replace(" | ", ". ")
        .replace("|", ", ")
        .replace(SLASH_BETWEEN_WORDS_REGEX, " au ")
        .replace(PARENS_REGEX, ", ")
    return s
}

/**
 * Converts a 24-hour clock time into authentic East African Swahili time!
 * (In Swahili, the day starts at 06:00 -> saa kumi na mbili asubuhi = 6:00 AM,
 *  07:00 -> saa moja asubuhi, 12:00 -> saa sita mchana, 14:30 -> saa nane na nusu mchana.)
 */
fun formatSwahiliTime(hour24: Int, minute: Int): String {
    val swHourNum = ((hour24 + 6) % 12).let { if (it == 0) 12 else it }
    val hourWord = when (swHourNum) {
        1 -> "moja"
        2 -> "mbili"
        3 -> "tatu"
        4 -> "nne"
        5 -> "tano"
        6 -> "sita"
        7 -> "saba"
        8 -> "nane"
        9 -> "tisa"
        10 -> "kumi"
        11 -> "kumi na moja"
        else -> "kumi na mbili"
    }
    val period = when (hour24) {
        in 5..11 -> "asubuhi"
        in 12..15 -> "mchana"
        in 16..18 -> "jioni"
        else -> "usiku"
    }
    return when (minute) {
        0 -> "saa $hourWord $period"
        15 -> "saa $hourWord na robo $period"
        30 -> "saa $hourWord na nusu $period"
        45 -> {
            val nextHour = (swHourNum % 12) + 1
            val nextWord = when (nextHour) {
                1 -> "moja"; 2 -> "mbili"; 3 -> "tatu"; 4 -> "nne"; 5 -> "tano"; 6 -> "sita"
                7 -> "saba"; 8 -> "nane"; 9 -> "tisa"; 10 -> "kumi"; 11 -> "kumi na moja"; else -> "kumi na mbili"
            }
            "saa $nextWord kasoro robo $period"
        }
        else -> "saa $hourWord na dakika $minute $period"
    }
}

fun formatSwahiliDateNow(): String {
    val cal = Calendar.getInstance()
    val dayName = when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "Jumatatu"
        Calendar.TUESDAY -> "Jumanne"
        Calendar.WEDNESDAY -> "Jumatano"
        Calendar.THURSDAY -> "Alhamisi"
        Calendar.FRIDAY -> "Ijumaa"
        Calendar.SATURDAY -> "Jumamosi"
        else -> "Jumapili"
    }
    val monthName = when (cal.get(Calendar.MONTH)) {
        Calendar.JANUARY -> "Januari"
        Calendar.FEBRUARY -> "Februari"
        Calendar.MARCH -> "Machi"
        Calendar.APRIL -> "Aprili"
        Calendar.MAY -> "Mei"
        Calendar.JUNE -> "Juni"
        Calendar.JULY -> "Julai"
        Calendar.AUGUST -> "Agosti"
        Calendar.SEPTEMBER -> "Septemba"
        Calendar.OCTOBER -> "Oktoba"
        Calendar.NOVEMBER -> "Novemba"
        else -> "Desemba"
    }
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val year = cal.get(Calendar.YEAR)
    return "Leo ni $dayName, tarehe $day mwezi wa $monthName, mwaka $year."
}

fun swahiliGreetingReply(input: String, userName: String): String? {
    val low = input.trim().lowercase().trimEnd('.', '!', '?')
    val respectName = userName.takeIf { it.isNotBlank() && !it.equals("Sir", ignoreCase = true) } ?: "Rafiki"
    return when (low) {
        "habari", "habari gani", "habari yako", "habari za leo" ->
            "Nzuri sana, $respectName! Namshukuru Mungu niko tayari. Nikusaidie nini leo?"
        "hujambo", "huambo" ->
            "Sijambo kabisa, $respectName! Habari za kwako? Niko hapa kukusaidia."
        "shikamoo" ->
            "Marahaba, $respectName! Karibu sana. Nifanye nini kwa ajili yako?"
        "mambo", "mambo vipi", "vipi" ->
            "Poa sana, $respectName! Mifumo yote iko sawa. Unataka tufanye nini sasa?"
        "asante", "ahsante", "asante sana", "nashukuru" ->
            "Karibu sana, $respectName! Ukisikia kuhitaji msaada mwingine, niambie tu."
        "habari za asubuhi" ->
            "Nzuri sana, $respectName! Nakutakia asubuhi njema yenye baraka. Tuanze na nini leo?"
        "habari za mchana" ->
            "Nzuri, $respectName! Mchana wako unaendeleaje? Niko tayari kukusaidia."
        "habari za jioni" ->
            "Nzuri sana, $respectName! Jioni njema. Kuna jambo lolote ninaloweza kukusaidia?"
        "habari za usiku", "usiku mwema" ->
            "Asante, $respectName! Nakutakia usiku mwema na mapumziko mema."
        else -> null
    }
}

const val SWAHILI_FLUENCY_INSTRUCTIONS = """
LANGUAGE DIRECTIVE — NATURAL SPOKEN KISWAHILI SANIFU:
- Respond ONLY in warm, eloquent, idiomatic standard East African Swahili (Kiswahili Sanifu), like a fluent Tanzanian or Kenyan radio presenter speaking face-to-face.
- Use flawless noun-class agreement (ngeli), accurate tense/subject/object markers (mnyambuliko na upatanisho wa kisarufi), and natural connectors (kwa sababu, hata hivyo, pamoja na hayo, basi, bila shaka).
- Avoid stiff word-for-word English translations, slang errors, bullet points, markdown, emojis, or awkward abbreviations (write "kwa mfano" instead of "k.m.", "asilimia" instead of "%", "na kadhalika" instead of "n.k.").
- Write smooth, natural spoken sentences with clear commas and periods so they flow effortlessly when read aloud.
- When mentioning clock times, use natural Swahili clock phrasing when helpful (e.g., "saa nane na nusu mchana").
- Respectfully address the user as "Mkuu", "Rafiki", or their preferred name — avoid sounding overly robotic or translated.
"""

const val AUTO_LANGUAGE_INSTRUCTIONS = """
LANGUAGE AWARENESS:
- Detect whether the user speaks or writes in Swahili (Kiswahili) or English.
- If the user uses Swahili (even short phrases like "habari", "angalia hii", "soma skrini", "unaona nini", "saa ngapi"), reply completely in warm, fluent, idiomatic spoken East African Swahili (Kiswahili Sanifu) with clean commas, no abbreviations, no markdown, and no literal English translations.
- Otherwise reply in clear, crisp English.
"""
