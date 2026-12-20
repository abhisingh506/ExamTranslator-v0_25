package com.examtranslator.demo

/**
 * v0.14 — turns Vosk's raw output ("what is your name") into a normal sentence ("What is your name?")
 * before it is translated.
 *
 * Vosk gives lower-case words without punctuation. Translation models are trained on normal sentences; on
 * bare lower-case fragments they guess more and tend to add or repeat words. A capital first letter and
 * end punctuation give a clearly better translation, and the voice gets proper sentence intonation.
 *
 * A wrong "?" changes the meaning, so it is only added for clear question shapes ("what is…", "do you…",
 * "how many…"). Exam instructions like "do not open the booklet" or "when you finish, raise your hand" stay
 * statements.
 */
object TextPrep {

    private val WH = setOf("what", "why", "how", "when", "where", "who", "whom", "whose", "which")
    private val AUX = setOf(
        "is", "are", "am", "was", "were", "do", "does", "did", "can", "could", "will", "would",
        "shall", "should", "have", "has", "had", "may", "might"
    )
    private val SUBJECT = setOf("you", "we", "i", "they", "he", "she", "it", "there", "anyone", "anybody", "everyone")
    private val HOW_Q = setOf("many", "much", "long", "often", "old", "far", "big", "about")
    private val WHAT_Q = setOf("kind", "type", "time", "about", "else", "happens", "happened")
    private val I_FORMS = Regex("""(?<![\p{L}\p{N}'])i(?=('(m|ll|ve|d))?(?![\p{L}\p{N}]))""")
    private val END_PUNCT = setOf('.', '!', '?', ':', ';', ',')

    fun sentence(raw: String): String {
        var s = raw.trim().replace(Regex("\\s+"), " ")
        if (s.isEmpty()) return s
        s = I_FORMS.replace(s, "I")
        s = numbersAfterQuestion(s)
        s = s.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        if (s.last() in END_PUNCT) return s
        return s + if (isQuestion(s)) "?" else "."
    }

    private val UNITS = mapOf("zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9)
    private val TEENS = mapOf("ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14,
        "fifteen" to 15, "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19)
    private val TENS = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60,
        "seventy" to 70, "eighty" to 80, "ninety" to 90)
    private val NUM_AFTER = setOf("question", "number", "no", "q")

    /**
     * v0.25 (session #177): "Question nineteen" -> Urdu "سوال نویں" (= ninth), "Question twenty two" -> "سوال بیس بیس".
     * A question number in digits is copied as it is by every translator: "Question 19". Only right after
     * "question" / "number" — "no one is on the road" stays words.
     */
    internal fun numbersAfterQuestion(s: String): String {
        val tok = s.split(' ')
        if (tok.size < 2) return s
        val out = ArrayList<String>(tok.size)
        var i = 0
        while (i < tok.size) {
            out += tok[i]
            val key = tok[i].lowercase().trimEnd('.', ',', ':')
            if (key in NUM_AFTER && i + 1 < tok.size) {
                fun bare(t: String) = t.lowercase().replace('-', ' ').trimEnd('.', ',', '?', '!', ':', ';')
                val parts = ArrayList<String>()
                var j = i + 1
                // "twenty-one" arrives as one token: split it
                while (j < tok.size && parts.size < 2) {
                    val b = bare(tok[j]).split(' ')
                    if (b.all { it in UNITS || it in TEENS || it in TENS }) { parts += b; j++ } else break
                }
                val n: Int? = when {
                    parts.isEmpty() -> null
                    parts.size >= 2 && parts[0] in TENS && parts[1] in UNITS -> TENS[parts[0]]!! + UNITS[parts[1]]!!
                    parts[0] in TENS -> TENS[parts[0]]
                    parts[0] in TEENS -> TEENS[parts[0]]
                    parts[0] in UNITS && key != "no" -> UNITS[parts[0]]   // "no one" stays words
                    else -> null
                }
                if (n != null) {
                    val used = if (parts.size >= 2 && parts[0] in TENS && parts[1] in UNITS) 2 else 1
                    // tokens consumed: count original tokens covering `used` number words
                    var k = i + 1; var covered = 0
                    while (covered < used) { covered += bare(tok[k]).split(' ').size; k++ }
                    val tail = tok[k - 1].takeLastWhile { it in ".,?!:;" }
                    out += "$n$tail"
                    i = k; continue
                }
            }
            i++
        }
        return out.joinToString(" ")
    }

    internal fun isQuestion(s: String): Boolean {
        val w = s.lowercase().split(' ').filter { it.isNotEmpty() }
        if (w.size < 2) return false
        val first = w[0]; val second = w[1]
        return when {
            first in WH && second in AUX -> true                    // "what is", "where did", "who can"
            first == "how" && second in HOW_Q -> true               // "how many", "how long"
            first == "what" && second in WHAT_Q -> true             // "what time", "what kind"
            first == "which" && (second == "one" || second == "of") -> true
            first in AUX && second in SUBJECT -> true               // "do you", "is there", "can we"
            else -> false                                           // "do not open…", "when you finish…"
        }
    }
}
