package com.ceemaster.app

import android.app.*
import android.os.Bundle
import android.os.CountDownTimer
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.max

data class MCQ(
    var subject: String, var question: String, var options: MutableList<String>,
    var answer: Int, var explanation: String = ""
)

class MainActivity : Activity() {
    private val bank = mutableListOf<MCQ>()
    private val prefs by lazy { getSharedPreferences("cee_master", MODE_PRIVATE) }
    private lateinit var root: LinearLayout
    private var testItems = mutableListOf<MCQ>()
    private var chosen = mutableMapOf<Int, Int>()
    private var index = 0
    private var timer: CountDownTimer? = null
    private var remainingMs = 180L * 60L * 1000L
    private var testActive = false
    private var durationMinutes = 180

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadBank()
        showHome()
    }

    private fun base(title: String) {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 18, 20, 18)
            setBackgroundColor(0xFFF5F7F6.toInt())
        }
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
        text(title, 25, true, 0xFF104B3D.toInt())
    }

    private fun text(s: String, size: Int = 16, bold: Boolean = false, color: Int = 0xFF202A27.toInt()) {
        root.addView(TextView(this).apply {
            text = s; textSize = size.toFloat(); setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(0, 8, 0, 8)
        })
    }

    private fun button(label: String, action: () -> Unit) {
        root.addView(Button(this).apply {
            text = label; isAllCaps = false
            setOnClickListener { action() }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 6; bottomMargin = 4 })
    }

    private fun field(hint: String, value: String = "", multiline: Boolean = false): EditText {
        return EditText(this).apply {
            this.hint = hint; setText(value); textSize = 16f
            if (multiline) { minLines = 3; gravity = Gravity.TOP; setSingleLine(false) }
        }
    }

    private fun showHome() {
        testActive = false; timer?.cancel()
        base("CEE MASTER")
        text("Medical CEE preparation • Offline question bank", 14, false, 0xFF5B6A64.toInt())
        text("${bank.size} questions in your library", 20, true)
        text("Subjects: Physics • Chemistry • Botany • Zoology • Mental Agility", 14)
        button("Start Mock Test") { configureTest() }
        button("Practice Questions") { startPractice() }
        button("Manage Questions / Import") { manageQuestions() }
        button("About marking & import format") { helpScreen() }
    }

    private fun helpScreen() {
        base("How to use CEE Master")
        text("Bulk import format", 19, true)
        text("""Q1. Which organelle produces most cellular ATP?
A. Nucleus
B. Mitochondria
C. Ribosome
D. Golgi body
Answer: B
Subject: Biology
Explanation: Mitochondria are the main site of aerobic ATP production.""")
        text("Separate questions with a blank line. Each question needs A–D options and an Answer line. Subject and Explanation are optional. Paste copied text into Manage Questions → Import pasted MCQs.")
        text("Mock tests start with a 180-minute default. You can change duration and question count before starting. Scoring defaults to +1 for correct and −0.25 for incorrect; unanswered questions score 0.")
        button("Back") { showHome() }
    }

    private fun manageQuestions() {
        base("Question Bank")
        text("Total: ${bank.size}", 18, true)
        button("Import pasted MCQs") { importDialog() }
        button("Add one question") { editDialog(null) }
        button("Export question bank as text") { exportDialog() }
        if (bank.isEmpty()) text("Your question bank is empty. Paste MCQs from your notes or a source you are allowed to use.")
        bank.take(100).forEachIndexed { i, q ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val label = TextView(this).apply {
                text = "${i + 1}. [${q.subject}] ${q.question}"
                textSize = 14f; setPadding(0, 10, 8, 10)
            }
            row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Button(this).apply { text = "Edit"; setOnClickListener { editDialog(i) } })
            row.addView(Button(this).apply { text = "×"; setOnClickListener {
                bank.removeAt(i); saveBank(); manageQuestions()
            } })
            root.addView(row)
        }
        if (bank.size > 100) text("Showing first 100 questions here. All questions remain available to tests.")
        button("Home") { showHome() }
    }

    private fun importDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18, 8, 18, 8) }
        val subject = EditText(this).apply { hint = "Default subject (e.g. Biology)" }
        val pasted = EditText(this).apply {
            hint = "Paste MCQs here"; minLines = 10; gravity = Gravity.TOP
            setSingleLine(false); textSize = 15f
        }
        box.addView(subject); box.addView(pasted)
        AlertDialog.Builder(this).setTitle("Import MCQs")
            .setMessage("Paste multiple questions in the format shown in Help.")
            .setView(box)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Import") { _, _ ->
                val parsed = parseQuestions(pasted.text.toString(), subject.text.toString().ifBlank { "General" })
                bank.addAll(parsed); saveBank()
                Toast.makeText(this, "Imported ${parsed.size} questions", Toast.LENGTH_LONG).show()
                manageQuestions()
            }.show()
    }

    private fun parseQuestions(raw: String, defaultSubject: String): List<MCQ> {
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        val starts = Regex("(?m)^\\s*(?:Q\\s*\\d+\\s*[.)]?)\\s*").findAll(normalized).map { it.range.first }.toList()
        val chunks = if (starts.isNotEmpty()) {
            starts.mapIndexed { i, start -> normalized.substring(start, if (i + 1 < starts.size) starts[i + 1] else normalized.length) }
        } else normalized.split(Regex("\\n\\s*\\n+"))
        val result = mutableListOf<MCQ>()
        for (chunk in chunks) {
            val lines = chunk.lines().map { it.trim() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val qLine = lines.first().replace(Regex("^Q\\s*\\d+\\s*[.)]?\\s*", RegexOption.IGNORE_CASE), "").trim()
            val opts = MutableList(4) { "" }
            var answer = -1; var subject = defaultSubject; var explanation = ""
            for (line in lines.drop(1)) {
                val m = Regex("^([A-Da-d])[.)]\\s*(.*)$").find(line)
                if (m != null) opts[m.groupValues[1].uppercase(Locale.ROOT)[0] - 'A'] = m.groupValues[2].trim()
                Regex("^(?:Answer|Ans|Correct\\s*answer)\\s*[:.-]\\s*([A-Da-d])", RegexOption.IGNORE_CASE).find(line)?.let {
                    answer = it.groupValues[1].uppercase(Locale.ROOT)[0] - 'A'
                }
                Regex("^Subject\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE).find(line)?.let { subject = it.groupValues[1].trim() }
                Regex("^Explanation\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE).find(line)?.let { explanation = it.groupValues[1].trim() }
            }
            if (qLine.isNotBlank() && opts.all { it.isNotBlank() } && answer in 0..3)
                result.add(MCQ(subject.ifBlank { defaultSubject }, qLine, opts, answer, explanation))
        }
        return result
    }

    private fun editDialog(position: Int?) {
        val old = position?.let { bank.getOrNull(it) }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16, 4, 16, 4) }
        val sub = field("Subject", old?.subject ?: "Biology")
        val q = field("Question", old?.question ?: "", true)
        val opts = (0..3).map { field("Option ${'A' + it}", old?.options?.get(it) ?: "") }
        val ans = field("Correct option (A, B, C or D)", old?.let { ('A' + it.answer).toString() } ?: "A")
        val exp = field("Explanation (optional)", old?.explanation ?: "", true)
        listOf(sub, q, *opts.toTypedArray(), ans, exp).forEach { box.addView(it) }
        AlertDialog.Builder(this).setTitle(if (old == null) "Add question" else "Edit question")
            .setView(ScrollView(this).apply { addView(box) })
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val a = ans.text.toString().trim().uppercase(Locale.ROOT).firstOrNull()?.minus('A') ?: -1
                if (q.text.isBlank() || opts.any { it.text.isBlank() } || a !in 0..3) {
                    Toast.makeText(this, "Enter a question, all four options and answer A–D", Toast.LENGTH_LONG).show()
                } else {
                    val item = MCQ(sub.text.toString().ifBlank { "General" }, q.text.toString(),
                        opts.map { it.text.toString() }.toMutableList(), a, exp.text.toString())
                    if (position == null) bank.add(item) else bank[position] = item
                    saveBank(); manageQuestions()
                }
            }.show()
    }

    private fun exportDialog() {
        val out = bank.joinToString("\n\n") { q ->
            "${q.question}\nA. ${q.options[0]}\nB. ${q.options[1]}\nC. ${q.options[2]}\nD. ${q.options[3]}\nAnswer: ${'A' + q.answer}\nSubject: ${q.subject}\nExplanation: ${q.explanation}"
        }
        val e = EditText(this).apply { setText(out); minLines = 8; setTextIsSelectable(true) }
        AlertDialog.Builder(this).setTitle("Export text").setMessage("Select and copy the text below.")
            .setView(e).setPositiveButton("Close", null).show()
    }

    private fun configureTest() {
        if (bank.isEmpty()) { Toast.makeText(this, "Import questions first", Toast.LENGTH_LONG).show(); manageQuestions(); return }
        base("Set up mock test")
        val count = field("Number of questions (max ${bank.size})", minOf(200, bank.size).toString())
        val mins = field("Duration in minutes", "180")
        val subject = EditText(this).apply { hint = "Subject filter (leave blank for all)" }
        root.addView(count); root.addView(mins); root.addView(subject)
        button("Start test") {
            val n = (count.text.toString().toIntOrNull() ?: 0).coerceIn(1, bank.size)
            durationMinutes = (mins.text.toString().toIntOrNull() ?: 180).coerceIn(1, 600)
            val filtered = if (subject.text.isBlank()) bank else bank.filter { it.subject.contains(subject.text.toString(), true) }
            if (filtered.isEmpty()) Toast.makeText(this, "No questions match that subject", Toast.LENGTH_LONG).show()
            else {
                testItems = filtered.shuffled().take(n).toMutableList()
                chosen.clear(); index = 0; remainingMs = durationMinutes * 60L * 1000L
                testActive = true; showTest(); startTimer()
            }
        }
        button("Back") { showHome() }
    }

    private fun startPractice() {
        if (bank.isEmpty()) { manageQuestions(); return }
        testItems = bank.shuffled().take(minOf(20, bank.size)).toMutableList()
        chosen.clear(); index = 0; remainingMs = 60L * 60L * 1000L
        testActive = false; showTest()
    }

    private fun startTimer() {
        timer?.cancel()
        timer = object : CountDownTimer(remainingMs, 1000) {
            override fun onTick(ms: Long) { remainingMs = ms; findViewById<TextView>(1001)?.text = "Time left: ${formatTime(ms)}" }
            override fun onFinish() { remainingMs = 0; submitTest(true) }
        }.start()
    }

    private fun formatTime(ms: Long): String {
        val sec = max(0L, ms / 1000)
        return String.format(Locale.ROOT, "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
    }

    private fun showTest() {
        base(if (testActive) "Mock Test" else "Practice")
        val timerText = TextView(this).apply { id = 1001; text = if (testActive) "Time left: ${formatTime(remainingMs)}" else "Practice mode"; textSize = 18f; setTypeface(null, Typeface.BOLD) }
        root.addView(timerText)
        text("Question ${index + 1} of ${testItems.size}", 15, true)
        val q = testItems[index]
        text("[${q.subject}]", 13, false, 0xFF176B55.toInt())
        text(q.question, 19, true)
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        q.options.forEachIndexed { i, option ->
            val rb = RadioButton(this).apply {
                text = "${'A' + i}. $option"; textSize = 16f; setPadding(4, 12, 4, 12); id = 2000 + i
                isChecked = chosen[index] == i
            }
            group.addView(rb)
        }
        group.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId >= 2000) chosen[index] = checkedId - 2000
        }
        root.addView(group)
        button("Previous") { if (index > 0) { index--; showTest() } }
        button("Next") { if (index < testItems.lastIndex) { index++; showTest() } }
        text("${chosen.size} answered • ${testItems.size - chosen.size} unanswered", 14)
        button("Submit Test") { confirmSubmit() }
        button("Exit to Home") { AlertDialog.Builder(this).setMessage("Exit this test? Your current attempt will be discarded.")
            .setNegativeButton("Stay", null).setPositiveButton("Exit") { _, _ -> timer?.cancel(); showHome() }.show() }
    }

    private fun confirmSubmit() {
        AlertDialog.Builder(this).setTitle("Submit test?")
            .setMessage("You have answered ${chosen.size} of ${testItems.size} questions.")
            .setNegativeButton("Continue test", null)
            .setPositiveButton("Submit") { _, _ -> submitTest(false) }.show()
    }

    private fun submitTest(auto: Boolean) {
        timer?.cancel()
        testActive = false
        val correct = testItems.indices.count { chosen[it] == testItems[it].answer }
        val wrong = testItems.indices.count { chosen[it] != null && chosen[it] != testItems[it].answer }
        val unanswered = testItems.size - correct - wrong
        val score = correct - wrong * 0.25
        base(if (auto) "Time is up — Result" else "Test Result")
        text("Score: ${"%.2f".format(Locale.ROOT, score)} / ${testItems.size}", 25, true, 0xFF104B3D.toInt())
        text("Correct: $correct    Incorrect: $wrong    Unanswered: $unanswered", 16)
        text("Percentage: ${"%.1f".format(Locale.ROOT, correct * 100.0 / testItems.size)}%", 18, true)
        button("Review answers") { reviewScreen() }
        button("Home") { showHome() }
    }

    private fun reviewScreen() {
        base("Answer Review")
        testItems.forEachIndexed { i, q ->
            val picked = chosen[i]
            text("${i + 1}. ${q.question}", 16, true)
            text("Your answer: ${if (picked == null) "Not answered" else "${'A' + picked}. ${q.options[picked]}"}")
            text("Correct: ${'A' + q.answer}. ${q.options[q.answer]}", 14, true, 0xFF176B55.toInt())
            if (q.explanation.isNotBlank()) text("Explanation: ${q.explanation}", 14)
        }
        button("Home") { showHome() }
    }

    private fun saveBank() {
        val arr = JSONArray()
        bank.forEach { q ->
            arr.put(JSONObject().put("subject", q.subject).put("question", q.question)
                .put("options", JSONArray(q.options)).put("answer", q.answer).put("explanation", q.explanation))
        }
        prefs.edit().putString("bank", arr.toString()).apply()
    }

    private fun loadBank() {
        val raw = prefs.getString("bank", null) ?: return
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i); val opts = o.getJSONArray("options")
                bank.add(MCQ(o.optString("subject", "General"), o.getString("question"),
                    MutableList(4) { opts.getString(it) }, o.getInt("answer"), o.optString("explanation", "")))
            }
        } catch (_: Exception) { bank.clear() }
    }

    override fun onDestroy() { timer?.cancel(); super.onDestroy() }
}
