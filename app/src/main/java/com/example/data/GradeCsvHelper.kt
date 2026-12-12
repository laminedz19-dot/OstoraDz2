package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

object GradeCsvHelper {

    fun exportAndShareGradesCsv(
        context: Context,
        classLabel: String,
        termLabel: String,
        grades: List<StudentGrade>
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeClass = classLabel.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF_-]"), "_")
        val outFile = File(dir, "OstoraDz_Grades_${safeClass}_${System.currentTimeMillis()}.csv")

        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel & Google Sheets display Arabic RTL cleanly
        sb.append('\uFEFF')
        sb.appendLine("الاسم واللقب,القسم,المستوى,الفصل,التقويم المستمر,الفرض,الاختبار,المعدل الفصلي,الملاحظة")
        grades.forEach { g ->
            val avgStr = String.format(Locale.US, "%.2f", g.computeTermAverage())
            sb.appendLine(
                listOf(
                    csvEscape(g.studentName),
                    csvEscape(g.classGroup),
                    csvEscape(g.level),
                    csvEscape(termLabel),
                    g.continuousEval.toString(),
                    g.testScore.toString(),
                    g.examScore.toString(),
                    avgStr,
                    csvEscape(g.observation)
                ).joinToString(",")
            )
        }
        outFile.writeText(sb.toString(), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "كشف نقاط $classLabel ($termLabel)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "مشاركة ملف النقاط (Excel / CSV)").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        outFile
    }

    /**
     * Generates an authentic Algerian Middle School (CEM) Raqmana term observation
     * based on the computed term average and continuous evaluation score.
     */
    fun generateAutoObservation(avg: Double, continuousEval: Double = avg): String = when {
        avg >= 17.5 -> "نتائج ممتازة جداً، واصل هذا التفوق والاجتهاد"
        avg >= 15.0 -> "عمل ممتاز ونتائج مشرّفة، واصل على هذا المنوال"
        avg >= 13.0 -> "نتائج جيدة ومجهود مستحسن، يمكنك الوصول للامتياز"
        avg >= 11.0 -> "نتائج حسنة، بإمكانك تقديم الأفضل بمزيد من التركيز"
        avg >= 10.0 -> if (continuousEval >= 13.0) {
            "نتائج متوسطة مع انضباط حسن، ركّز أكثر في الاختبارات"
        } else {
            "نتائج متوسطة، يلزمك بذل مجهود أكبر في المراجعة"
        }
        avg >= 8.0 -> "دون المعدل، يحتاج للمراجعة المنتظمة وحصص المعالجة"
        else -> "نتائج ضعيفة، ضرورة المتابعة المستمرة والدعم البيداغوجي"
    }

    fun buildRaqmanaCopyText(
        classLabel: String,
        termLabel: String,
        grades: List<StudentGrade>
    ): String = buildString {
        appendLine("كشف ملاحظات الأرضية الرقمية — $classLabel ($termLabel)")
        appendLine("----------------------------------------")
        grades.sortedBy { it.studentName }.forEachIndexed { idx, g ->
            val avg = g.computeTermAverage()
            val remark = g.observation.ifBlank { generateAutoObservation(avg, g.continuousEval) }
            appendLine("${idx + 1}. ${g.studentName} | المعدل: ${String.format(Locale.US, "%.2f", avg)} | $remark")
        }
    }

    fun exportAndShareRaqmanaCsv(
        context: Context,
        classLabel: String,
        termLabel: String,
        grades: List<StudentGrade>
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeClass = classLabel.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF_-]"), "_")
        val outFile = File(dir, "OstoraDz_Raqmana_${safeClass}_${System.currentTimeMillis()}.csv")

        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("الرقم,الاسم واللقب,التقويم المستمر,الفرض,الاختبار,المعدل الفصلي,التقدير والملاحظة (الأرضية الرقمية)")
        grades.sortedBy { it.studentName }.forEachIndexed { idx, g ->
            val avg = g.computeTermAverage()
            val avgStr = String.format(Locale.US, "%.2f", avg)
            val remark = g.observation.ifBlank { generateAutoObservation(avg, g.continuousEval) }
            sb.appendLine(
                listOf(
                    (idx + 1).toString(),
                    csvEscape(g.studentName),
                    g.continuousEval.toString(),
                    g.testScore.toString(),
                    g.examScore.toString(),
                    avgStr,
                    csvEscape(remark)
                ).joinToString(",")
            )
        }
        outFile.writeText(sb.toString(), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "ملف الأرضية الرقمية - $classLabel ($termLabel)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "مشاركة ملف الأرضية الرقمية (CSV)").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        outFile
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        } ?: throw IllegalStateException("تعذر فتح الملف المختار")
    }

    fun parseCsvText(
        rawText: String,
        defaultClass: String,
        defaultLevel: String,
        defaultTerm: String
    ): List<StudentGrade> {
        val cleaned = rawText.removePrefix("\uFEFF")
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val result = mutableListOf<StudentGrade>()

        lines.forEachIndexed { idx, line ->
            val delimiter = if (line.count { it == ';' } >= line.count { it == ',' } && ';' in line) ';' else ','
            val cols = splitCsvLine(line, delimiter).map { it.trim().trim('"') }
            if (cols.isEmpty()) return@forEachIndexed

            val first = cols[0]
            if (idx == 0 && (first.contains("الاسم") || first.contains("اللقب") || first.equals("name", true) || first.equals("nom", true))) {
                return@forEachIndexed
            }
            if (first.isBlank()) return@forEachIndexed

            fun parseScore(raw: String?): Double =
                raw?.replace(',', '.')?.toDoubleOrNull()?.coerceIn(0.0, 20.0) ?: 0.0

            val grade = when {
                // Full exported format: name, class, level, term, cont, test, exam, avg, obs
                cols.size >= 7 && cols[2] in listOf("1AM", "2AM", "3AM", "4AM") -> StudentGrade(
                    studentName = first.take(100),
                    classGroup = cols[1].ifBlank { defaultClass }.take(40),
                    level = cols[2],
                    term = defaultTerm,
                    continuousEval = parseScore(cols.getOrNull(4)),
                    testScore = parseScore(cols.getOrNull(5)),
                    examScore = parseScore(cols.getOrNull(6)),
                    observation = cols.getOrNull(8).orEmpty().take(300)
                )
                // Compact format: name, cont, test, exam [, obs]
                cols.size >= 4 -> StudentGrade(
                    studentName = first.take(100),
                    classGroup = defaultClass,
                    level = defaultLevel,
                    term = defaultTerm,
                    continuousEval = parseScore(cols.getOrNull(1)),
                    testScore = parseScore(cols.getOrNull(2)),
                    examScore = parseScore(cols.getOrNull(3)),
                    observation = cols.getOrNull(4).orEmpty().take(300)
                )
                // Name-only or name + continuous eval
                else -> StudentGrade(
                    studentName = first.take(100),
                    classGroup = defaultClass,
                    level = defaultLevel,
                    term = defaultTerm,
                    continuousEval = parseScore(cols.getOrNull(1)),
                    testScore = parseScore(cols.getOrNull(2)),
                    examScore = 0.0
                )
            }
            result.add(grade)
        }
        return result
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"') || clean.contains(';')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val cols = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    cols.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        cols.add(current.toString())
        return cols
    }
}
