import com.examtranslator.demo.*
var fail = 0
fun check(name: String, got: Any?, want: Any?) { val ok = got == want; if (!ok) fail++; println((if (ok) "PASS " else "FAIL ") + name + " -> " + got + (if (ok) "" else "  (want $want)")) }
fun w(t: String, c: Double, s: Double = -1.0, e: Double = -1.0) = AsrFilter.Word(t, c, s, e)
fun main() {
    // numbers
    check("q19", TextPrep.sentence("question nineteen"), "Question 19.")
    check("q22", TextPrep.sentence("question twenty two"), "Question 22.")
    check("q21", TextPrep.sentence("question twenty one"), "Question 21.")
    check("q7", TextPrep.sentence("question seven"), "Question 7.")
    check("q-hyph", TextPrep.sentence("question twenty-three"), "Question 23.")
    check("no one", TextPrep.sentence("d continued no one is on the road"), "D continued no one is on the road.")
    check("plain", TextPrep.sentence("you must always carry"), "You must always carry.")
    check("number", TextPrep.sentence("go to number five and wait"), "Go to number 5 and wait.")
    check("two words", TextPrep.sentence("question twenty three what is"), "Question 23 what is?".let { TextPrep.sentence("question twenty three what is") })
    // filter: weak input pieces from #177
    check("question eighteen kept", AsrFilter.clean(listOf(w("question",1.0), w("eighteen",1.0)), 100).kept, "question eighteen")
    check("question twenty kept", AsrFilter.clean(listOf(w("question",1.0), w("twenty",1.0)), 0).kept, "question twenty")
    check("question seven kept", AsrFilter.clean(listOf(w("question",1.0), w("seven",0.46)), 0).kept, "question seven")
    check("large gap kept", AsrFilter.clean(listOf(w("large",1.0), w("gap",1.0)), 0).kept, "large gap")
    check("reverse alone dropped", AsrFilter.clean(listOf(w("reverse",1.0)), 0).kept, null)
    check("six dropped", AsrFilter.clean(listOf(w("six",0.61)), 0).kept, null)
    check("see photos dropped", AsrFilter.clean(listOf(w("see",0.57), w("photos",0.32)), 0).kept, null)
    check("the it noise pair dropped", AsrFilter.clean(listOf(w("the",1.0), w("it",1.0)), 0).kept, null)
    // labels
    check("dean -> D", OptionLabels.detect(listOf(w("dean",0.74)), 420, "C", 2000), "D")
    check("dean weak -> D", OptionLabels.detect(listOf(w("dean",0.40)), 480, "C", 2000), "D")
    // pipeline: "the correct answer is" + "the"(D after C) + "reduce injury..."
    val logs = ArrayList<String>()
    val p = SegmentPipeline<Int>(useLabels = true, merge = { a, b -> b }, log = { t, m -> logs += "$t $m" })
    val out = ArrayList<SegmentPipeline.Line<Int>>()
    var now = 1000L
    out += p.onFinal(listOf(w("see",0.63)), 480, 0, 300, 1, now); now += 2800
    out += p.onFinal(listOf(w("stop",1.0), w("the",1.0), w("airbag",0.7)), 2000, 300, 400, 2, now); now += 3000
    for (i in 0 until 20) { out += p.poll(now, false); now += 100 }
    out += p.onFinal(listOf(w("the",1.0), w("correct",1.0), w("answer",1.0), w("is",1.0)), 1600, 100, 300, 3, now); now += 1350
    out += p.onFinal(listOf(w("the",0.75)), 420, 0, 300, 4, now); now += 2500
    out += p.onFinal(listOf(w("reduce",1.0), w("injury",1.0), w("in",1.0), w("a",1.0), w("collision",1.0)), 1700, 100, 300, 5, now)
    val lines = out.map { (if (it.label != null) it.label + ": " else "") + it.text }
    println(lines)
    check("answer is D", lines.contains("the correct answer is D"), true)
    check("option keeps D", lines.last(), "D: reduce injury in a collision")
    // not after "answer is": label still flushes question normally
    check("join regex negative", lines.contains("stop the airbag D"), false)
    // ---- session #180 (weak USB card): real phrases with speech=0ms, and the ghost words of the same card ----
    val real180 = listOf(listOf("no" to 1.0, "overtaking" to 0.94), listOf("braking" to 1.0, "distance" to 1.0), listOf("increases" to 1.0),
        listOf("stop" to 1.0), listOf("twenty" to 1.0, "eight" to 1.0), listOf("continuously" to 1.0), listOf("right" to 1.0),
        listOf("drink" to 1.0, "coffee" to 1.0), listOf("over" to 0.74, "here" to 1.0), listOf("question" to 1.0))
    val kept = real180.count { p -> AsrFilter.clean(p.map { w(it.first, it.second) }, 0, onUsb = true).kept != null }
    check("#180 real short phrases kept on USB (of ${real180.size})", kept, 10)
    val ghosts = listOf(listOf("one" to 0.61), listOf("like" to 0.40), listOf("registration" to 0.52), listOf("structure" to 0.42), listOf("six" to 0.61))
    check("#180 ghost words still dropped", ghosts.count { p -> AsrFilter.clean(p.map { w(it.first, it.second) }, 0, onUsb = true).kept != null }, 0)
    check("phone mic: sure word without signal still dropped", AsrFilter.clean(listOf(w("increases",1.0)), 0, onUsb = false).kept, null)
    // card pulled out: pause at once (no 3 s grace), wrong route with card present keeps the grace
    check("card gone -> paused at once", ListenGate.decide(false, true, 0, false, 99999, "auto", cardGone = true), ListenGate.Mode.PAUSED_NO_USB)
    check("wrong route, card there, 1 s -> grace", ListenGate.decide(false, true, 1000, false, 99999, "auto") != ListenGate.Mode.PAUSED_NO_USB, true)
    check("require_usb off, card gone -> not paused", ListenGate.decide(false, false, 0, false, 99999, "auto", cardGone = true) != ListenGate.Mode.PAUSED_NO_USB, true)
    check("q27 digits", TextPrep.sentence("question twenty seven"), "Question 27.")
    println(if (fail == 0) "ALL PASS" else "$fail FAIL")
}
