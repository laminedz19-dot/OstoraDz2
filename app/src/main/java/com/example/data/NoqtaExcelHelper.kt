package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Xml
import androidx.core.content.FileProvider
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Zero-dependency real Microsoft Excel (.xlsx) importer & exporter for "نقطة" (Noqta),
 * compatible with Algerian Ministry of Education (الرقمنة) sheets and Microsoft Excel / Google Sheets.
 * Falls back cleanly to CSV/TSV when the user picks a text file.
 */
object NoqtaExcelHelper {

    data class ImportResult(
        val grades: List<StudentGrade>,
        val detectedFormat: String,
        val skippedRows: Int,
        val warnings: List<String>
    )

    fun importFromUri(
        context: Context,
        uri: Uri,
        defaultClass: String,
        defaultLevel: String,
        defaultTerm: String
    ): Result<ImportResult> = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("تعذر فتح الملف المختار")

        val isZipXlsx = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

        if (isZipXlsx) {
            val rows = parseXlsxBytesToRows(bytes)
            if (rows.isEmpty()) {
                throw IllegalStateException("ملف Excel فارغ أو لا يحتوي على ورقة بيانات صالحة")
            }
            mapRowsToGrades(rows, defaultClass, defaultLevel, defaultTerm, "Excel (.xlsx)")
        } else {
            val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
            val parsed = GradeCsvHelper.parseCsvText(text, defaultClass, defaultLevel, defaultTerm)
            val warnings = parsed.count { it.examScore == 0.0 && it.testScore == 0.0 }.let { zeros ->
                if (zeros > 0) listOf("$zeros تلميذ بدون علامات فرض أو اختبار — تحقق من الأعمدة") else emptyList()
            }
            ImportResult(
                grades = parsed,
                detectedFormat = "CSV / نص",
                skippedRows = 0,
                warnings = warnings
            )
        }
    }

    private fun parseXlsxBytesToRows(bytes: ByteArray): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name.replace("\\", "/")
                if (name == "xl/sharedStrings.xml" || name == "xl/worksheets/sheet1.xml" ||
                    (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") && !entries.containsKey("__sheet__"))
                ) {
                    val data = readZipEntryBytes(zis)
                    if (name == "xl/sharedStrings.xml") {
                        entries["sharedStrings"] = data
                    } else if (name == "xl/worksheets/sheet1.xml" || !entries.containsKey("sheet")) {
                        entries["sheet"] = data
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sheetBytes = entries["sheet"]
            ?: throw IllegalStateException("لم يتم العثور على ورقة عمل داخل ملف Excel")
        val sharedStrings = entries["sharedStrings"]?.let { parseSharedStrings(it) }.orEmpty()
        return parseWorksheetXml(sheetBytes, sharedStrings)
    }

    private fun readZipEntryBytes(zis: ZipInputStream): ByteArray {
        val bos = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var read = zis.read(buf)
        while (read != -1) {
            bos.write(buf, 0, read)
            read = zis.read(buf)
        }
        return bos.toByteArray()
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inSi = false
        var inT = false
        val current = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            inSi = true
                            current.clear()
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) current.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inT = false
                        "si" -> {
                            list.add(current.toString().trim())
                            inSi = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var currentRow: MutableMap<Int, String>? = null
        var currentColIdx = -1
        var currentType: String? = null
        var inV = false
        var inIsT = false
        val valBuilder = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRow = sortedMapOf()
                        "c" -> {
                            val cellRef = parser.getAttributeValue(null, "r")
                            currentColIdx = if (cellRef != null) colRefToIndex(cellRef) else (currentColIdx + 1)
                            currentType = parser.getAttributeValue(null, "t")
                            valBuilder.clear()
                        }
                        "v" -> {
                            inV = true
                            valBuilder.clear()
                        }
                        "t" -> {
                            if (currentType == "inlineStr") {
                                inIsT = true
                                valBuilder.clear()
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inV || inIsT) {
                        valBuilder.append(parser.text.orEmpty())
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inV = false
                        "t" -> inIsT = false
                        "c" -> {
                            val raw = valBuilder.toString().trim()
                            val decoded = if (currentType == "s") {
                                val idx = raw.toIntOrNull()
                                if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                            } else {
                                raw
                            }
                            if (currentRow != null && currentColIdx >= 0) {
                                currentRow!![currentColIdx] = decoded
                            }
                            currentType = null
                        }
                        "row" -> {
                            val r = currentRow
                            if (!r.isNullOrEmpty()) {
                                val maxCol = r.keys.maxOrNull() ?: 0
                                val dense = (0..maxCol).map { r[it].orEmpty().trim() }
                                if (dense.any { it.isNotBlank() }) {
                                    rows.add(dense)
                                }
                            }
                            currentRow = null
                            currentColIdx = -1
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun colRefToIndex(ref: String): Int {
        var idx = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                idx = idx * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (idx - 1).coerceAtLeast(0)
    }

    private fun mapRowsToGrades(
        rows: List<List<String>>,
        defaultClass: String,
        defaultLevel: String,
        defaultTerm: String,
        formatLabel: String
    ): ImportResult {
        // Detect header row by searching first 12 rows (Raqmana files often have title rows on top)
        var headerRowIdx = -1
        var colName = -1
        var colFirstName = -1
        var colLastName = -1
        var colCont = -1
        var colTest = -1
        var colExam = -1
        var colObs = -1
        var colClass = -1

        for (i in 0 until minOf(rows.size, 14)) {
            val row = rows[i]
            val lowered = row.map { it.lowercase(Locale.ROOT) }
            val hasNameHeader = lowered.any {
                it.contains("الاسم") || it.contains("اللقب") || it.contains("التلميذ") ||
                    it.contains("name") || it.contains("nom") || it.contains("prenom")
            }
            val hasScoreHeader = lowered.any {
                it.contains("فرض") || it.contains("اختبار") || it.contains("تقويم") ||
                    it.contains("معدل") || it.contains("تقدير") || it.contains("ملاحظ")
            }
            if (hasNameHeader && (hasScoreHeader || row.size >= 3)) {
                headerRowIdx = i
                lowered.forEachIndexed { c, h ->
                    when {
                        h.contains("الاسم واللقب") || h.contains("اللقب والاسم") || h.contains("اسم التلميذ") -> if (colName < 0) colName = c
                        h.contains("اللقب") || h.contains("nom") -> if (colLastName < 0) colLastName = c
                        h.contains("الاسم") || h.contains("prenom") -> if (colFirstName < 0) colFirstName = c
                        h.contains("تقويم") || h.contains("مستمر") || h.contains("نشاط") -> if (colCont < 0) colCont = c
                        h.contains("فرض") || h.contains("devoir") -> if (colTest < 0) colTest = c
                        h.contains("اختبار") || h.contains("امتحان") || h.contains("comp") -> if (colExam < 0) colExam = c
                        h.contains("تقدير") || h.contains("ملاحظ") || h.contains("obs") -> if (colObs < 0) colObs = c
                        h.contains("قسم") || h.contains("فوج") || h.contains("class") -> if (colClass < 0) colClass = c
                    }
                }
                break
            }
        }

        val warnings = mutableListOf<String>()
        val result = mutableListOf<StudentGrade>()
        var skipped = 0

        val startIdx = if (headerRowIdx >= 0) headerRowIdx + 1 else 0
        fun parseScore(raw: String?): Double =
            raw?.replace(',', '.')?.replace(Regex("[^0-9.-]"), "")?.toDoubleOrNull()?.coerceIn(0.0, 20.0) ?: 0.0

        for (i in startIdx until rows.size) {
            val row = rows[i]
            val studentName = when {
                colName >= 0 -> row.getOrNull(colName).orEmpty().trim()
                colLastName >= 0 && colFirstName >= 0 -> "${row.getOrNull(colLastName).orEmpty().trim()} ${row.getOrNull(colFirstName).orEmpty().trim()}".trim()
                colLastName >= 0 -> row.getOrNull(colLastName).orEmpty().trim()
                colFirstName >= 0 -> row.getOrNull(colFirstName).orEmpty().trim()
                else -> {
                    // Fallback: skip leading pure numeric ID column (e.g. Raqmana row number or matricule)
                    val firstNonNum = row.indexOfFirst { cell ->
                        cell.isNotBlank() && cell.toDoubleOrNull() == null && cell.any { ch -> ch.isLetter() }
                    }
                    if (firstNonNum >= 0) row[firstNonNum].trim() else ""
                }
            }

            if (studentName.isBlank() || studentName.length < 2 || studentName.contains("المجموع") || studentName.contains("معدل القسم")) {
                skipped += 1
                continue
            }

            val contScore: Double
            val testScore: Double
            val examScore: Double
            val obs: String
            val cls = if (colClass >= 0) row.getOrNull(colClass).orEmpty().ifBlank { defaultClass } else defaultClass

            if (headerRowIdx >= 0 && (colCont >= 0 || colTest >= 0 || colExam >= 0)) {
                contScore = parseScore(if (colCont >= 0) row.getOrNull(colCont) else null)
                testScore = parseScore(if (colTest >= 0) row.getOrNull(colTest) else null)
                examScore = parseScore(if (colExam >= 0) row.getOrNull(colExam) else null)
                obs = if (colObs >= 0) row.getOrNull(colObs).orEmpty().trim().take(300) else ""
            } else {
                // Smart positional fallback: pull numeric cells <= 20 after student name
                val nameCol = row.indexOfFirst { it.trim() == studentName }.coerceAtLeast(0)
                val numericCells = row.drop(nameCol + 1).mapNotNull {
                    it.replace(',', '.').toDoubleOrNull()?.takeIf { v -> v in 0.0..20.0 }
                }
                contScore = numericCells.getOrNull(0) ?: 0.0
                testScore = numericCells.getOrNull(1) ?: 0.0
                examScore = numericCells.getOrNull(2) ?: 0.0
                obs = row.lastOrNull()?.takeIf { it.toDoubleOrNull() == null && it != studentName }.orEmpty().take(300)
            }

            result += StudentGrade(
                studentName = studentName.take(100),
                classGroup = cls.take(40),
                level = defaultLevel,
                term = defaultTerm,
                continuousEval = contScore,
                testScore = testScore,
                examScore = examScore,
                observation = obs
            )
        }

        if (headerRowIdx < 0) {
            warnings += "لم يُكتشف صف عناوين رسمي؛ تم اعتماد قراءة ذكية للأعمدة."
        }
        val missingObs = result.count { it.observation.isBlank() }
        if (missingObs > 0) {
            warnings += "$missingObs تلميذ بدون تقدير — يمكنك إدراج التقديرات تلقائياً من نقطة."
        }

        return ImportResult(
            grades = result,
            detectedFormat = formatLabel,
            skippedRows = skipped,
            warnings = warnings
        )
    }

    /**
     * Generates a genuine RTL Microsoft Excel (.xlsx) workbook with calculated averages,
     * estimations, and summary KPIs, ready for Excel, Google Sheets, and Raqmana.
     */
    fun exportAndShareNoqtaXlsx(
        context: Context,
        classLabel: String,
        termLabel: String,
        grades: List<StudentGrade>,
        weights: NoqtaWeights,
        tone: NoqtaRemarkTone,
        profile: TeacherProfile?
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeClass = classLabel.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF_-]"), "_")
        val outFile = File(dir, "Noqta_${safeClass}_${System.currentTimeMillis()}.xlsx")

        val analytics = NoqtaAnalysisEngine.analyze(grades, weights)
        val sorted = analytics.rankedStudents
        val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val schoolName = profile?.schoolName?.ifBlank { "المتوسطة" } ?: "المتوسطة"

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            append("""<sheetViews><sheetView rightToLeft="1" workbookViewId="0"/></sheetViews>""")
            append("""<cols>""")
            append("""<col min="1" max="1" width="6" customWidth="1"/>""")
            append("""<col min="2" max="2" width="28" customWidth="1"/>""")
            append("""<col min="3" max="3" width="10" customWidth="1"/>""")
            append("""<col min="4" max="4" width="12" customWidth="1"/>""")
            append("""<col min="5" max="5" width="12" customWidth="1"/>""")
            append("""<col min="6" max="6" width="12" customWidth="1"/>""")
            append("""<col min="7" max="7" width="14" customWidth="1"/>""")
            append("""<col min="8" max="8" width="42" customWidth="1"/>""")
            append("""</cols>""")
            append("<sheetData>")

            var r = 1
            fun addTextRow(values: List<String>, styleIdx: Int = 0) {
                append("""<row r="$r">""")
                values.forEachIndexed { c, v ->
                    val ref = "${('A' + c)}$r"
                    append("""<c r="$ref" t="inlineStr" s="$styleIdx"><is><t>${xmlEsc(v)}</t></is></c>""")
                }
                append("</row>")
                r += 1
            }

            addTextRow(listOf("نقطة — تقرير تحليل النتائج وإدراج التقديرات ($classLabel - $termLabel)"), styleIdx = 1)
            addTextRow(listOf("المؤسسة: $schoolName | الأستاذ(ة): $teacherName | المعاملات: ${weights.formulaLabel()}"))
            addTextRow(
                listOf(
                    "عدد التلاميذ: ${analytics.totalStudents}",
                    "معدل القسم: ${fmt2(analytics.classAverage)}",
                    "نسبة النجاح: ${analytics.passRatePercent}%",
                    "أعلى معدل: ${fmt2(analytics.highestAverage)}",
                    "أدنى معدل: ${fmt2(analytics.lowestAverage)}"
                )
            )
            addTextRow(emptyList())
            addTextRow(
                listOf("الرقم", "الاسم واللقب", "القسم", "التقويم", "الفرض", "الاختبار", "المعدل /20", "التقدير والملاحظة"),
                styleIdx = 1
            )

            sorted.forEachIndexed { idx, (g, avg) ->
                val obs = g.observation.ifBlank { tone.generate(avg, g.continuousEval) }
                val rowStyle = when {
                    avg < 10.0 -> 3
                    avg >= 15.0 -> 2
                    else -> 0
                }
                append("""<row r="$r">""")
                append("""<c r="A$r" s="$rowStyle"><v>${idx + 1}</v></c>""")
                append("""<c r="B$r" t="inlineStr" s="$rowStyle"><is><t>${xmlEsc(g.studentName)}</t></is></c>""")
                append("""<c r="C$r" t="inlineStr" s="$rowStyle"><is><t>${xmlEsc(g.classGroup)}</t></is></c>""")
                append("""<c r="D$r" s="$rowStyle"><v>${fmt2(g.continuousEval)}</v></c>""")
                append("""<c r="E$r" s="$rowStyle"><v>${fmt2(g.testScore)}</v></c>""")
                append("""<c r="F$r" s="$rowStyle"><v>${fmt2(g.examScore)}</v></c>""")
                append("""<c r="G$r" s="$rowStyle"><v>${fmt2(avg)}</v></c>""")
                append("""<c r="H$r" t="inlineStr" s="$rowStyle"><is><t>${xmlEsc(obs)}</t></is></c>""")
                append("</row>")
                r += 1
            }

            append("</sheetData></worksheet>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="نقطة - النتائج" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val wbRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val styles = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="5">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF09422F"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE6F4EE"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFCE8E6"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellXfs count="4">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="0" applyFill="1"/>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="0" applyFill="1"/>
  </cellXfs>
</styleSheet>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun put(path: String, content: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("[Content_Types].xml", contentTypes)
            put("_rels/.rels", rootRels)
            put("xl/workbook.xml", workbook)
            put("xl/_rels/workbook.xml.rels", wbRels)
            put("xl/styles.xml", styles)
            put("xl/worksheets/sheet1.xml", sheetXml)
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "نقطة — كشف وتقديرات $classLabel ($termLabel)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "مشاركة ملف Excel (.xlsx) — نقطة")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        outFile
    }

    private fun fmt2(v: Double): String = String.format(Locale.US, "%.2f", v)

    private fun xmlEsc(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
        .replace("\r", " ")
        .replace("\n", " ")
}
