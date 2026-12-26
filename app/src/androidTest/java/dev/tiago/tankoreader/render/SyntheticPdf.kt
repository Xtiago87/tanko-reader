package dev.tiago.tankoreader.render

import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.File
import kotlin.random.Random

/**
 * Generates a manga-like PDF with no copyrighted content: panels, speech balloons, hatching and
 * text drawn as vectors, so every page costs real rasterization work.
 */
object SyntheticPdf {

    const val PAGE_WIDTH = 595 // A5-ish portrait in points
    const val PAGE_HEIGHT = 842

    /** [shapes]: small circles in each of the 6 panels; what makes a page slow to render. */
    fun create(file: File, pages: Int, seed: Int = 7, shapes: Int = 25): File {
        val random = Random(seed)
        val document = PdfDocument()
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f; color = Color.BLACK }
        try {
            for (index in 0 until pages) {
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create()
                val page = document.startPage(info)
                val canvas = page.canvas
                // 2 x 3 panels.
                val panelW = (PAGE_WIDTH - 60) / 2f
                val panelH = (PAGE_HEIGHT - 80) / 3f
                for (row in 0 until 3) for (col in 0 until 2) {
                    val left = 20f + col * (panelW + 20f)
                    val top = 20f + row * (panelH + 20f)
                    fill.color = Color.rgb(random.nextInt(180, 255), random.nextInt(180, 255), random.nextInt(180, 255))
                    canvas.drawRect(left, top, left + panelW, top + panelH, fill)
                    // Screentone-like hatching.
                    stroke.strokeWidth = 0.6f
                    stroke.color = Color.DKGRAY
                    var x = left
                    while (x < left + panelW) {
                        canvas.drawLine(x, top, (x + 30f).coerceAtMost(left + panelW), top + panelH / 3f, stroke)
                        x += 6f
                    }
                    // Shapes.
                    repeat(shapes) {
                        fill.color = Color.rgb(random.nextInt(0, 120), random.nextInt(0, 120), random.nextInt(0, 120))
                        canvas.drawCircle(
                            left + random.nextFloat() * panelW,
                            top + panelH / 3f + random.nextFloat() * panelH * 2f / 3f,
                            2f + random.nextFloat() * 10f,
                            fill,
                        )
                    }
                    // Speech balloon.
                    fill.color = Color.WHITE
                    canvas.drawOval(left + 10f, top + 10f, left + panelW * 0.6f, top + 60f, fill)
                    stroke.strokeWidth = 2f
                    stroke.color = Color.BLACK
                    canvas.drawOval(left + 10f, top + 10f, left + panelW * 0.6f, top + 60f, stroke)
                    canvas.drawText("Página ${index + 1}", left + 30f, top + 40f, text)
                    canvas.drawRect(left, top, left + panelW, top + panelH, stroke)
                }
                document.finishPage(page)
            }
            file.outputStream().use { document.writeTo(it) }
        } finally {
            document.close()
        }
        return file
    }

    /** A one-page PDF locked with a password: the keys below match no empty password. */
    fun createPasswordProtected(file: File): File {
        val key = "5A".repeat(32)
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_WIDTH $PAGE_HEIGHT] >>",
            "<< /Filter /Standard /V 1 /R 2 /P -4 /O <$key> /U <$key> >>",
        )
        val pdf = StringBuilder("%PDF-1.4\n")
        val offsets = objects.mapIndexed { index, body ->
            pdf.length.also { pdf.append("${index + 1} 0 obj\n$body\nendobj\n") }
        }
        val xref = pdf.length
        pdf.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { pdf.append(it.toString().padStart(10, '0')).append(" 00000 n \n") }
        val id = "00".repeat(16)
        pdf.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R /Encrypt 4 0 R /ID [<$id> <$id>] >>\n")
        pdf.append("startxref\n$xref\n%%EOF\n")
        return file.apply { writeText(pdf.toString(), Charsets.US_ASCII) }
    }
}
