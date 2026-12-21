package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.caverock.androidsvg.SVG

internal object SvgBitmapRenderer {

    private val XML_DECLARATION_REGEX = Regex("<\\?xml[^>]*\\?>", RegexOption.IGNORE_CASE)
    private val DOCTYPE_REGEX = Regex("<!DOCTYPE[^>]*>", RegexOption.IGNORE_CASE)
    private val COMMENT_REGEX = Regex("<!--[\\s\\S]*?-->")
    private val SCRIPT_TAG_REGEX = Regex("<script\\b[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE)
    private val FOREIGN_OBJ_REGEX = Regex("<foreignObject\\b[^>]*>[\\s\\S]*?</foreignObject>", RegexOption.IGNORE_CASE)
    private val STYLE_TAG_REGEX = Regex("<style\\b[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE)
    private val TEXT_TAG_REGEX = Regex("<text\\b[^>]*>[\\s\\S]*?</text>", RegexOption.IGNORE_CASE)
    private val TSPAN_TAG_REGEX = Regex("<tspan\\b[^>]*>[\\s\\S]*?</tspan>", RegexOption.IGNORE_CASE)
    private val SELF_CLOSING_IMAGE_REGEX = Regex("<image\\b[^>]*/>", RegexOption.IGNORE_CASE)
    private val IMAGE_TAG_REGEX = Regex("<image\\b[^>]*>[\\s\\S]*?</image>", RegexOption.IGNORE_CASE)
    private val EVENT_HANDLER_REGEX = Regex("\\s+on[a-zA-Z]+\\s*=\\s*(\"[^\"]*\"|'[^']*')", RegexOption.IGNORE_CASE)
    private val EXTERNAL_HREF_REGEX = Regex("\\s+(?:xlink:)?href\\s*=\\s*[\"'](?:https?|data|file|javascript):[^\"']*[\"']", RegexOption.IGNORE_CASE)
    private val CODE_FENCE_REGEX = Regex("```(?:svg|xml|html|json)?\\s*", RegexOption.IGNORE_CASE)
    private val STRAY_AMPERSAND_REGEX = Regex("&(?!amp;|lt;|gt;|quot;|apos;|#\\d+;|#x[0-9a-fA-F]+;)")

    fun sanitizeSvg(rawSvg: String): String {
        val cleanedInput = CODE_FENCE_REGEX.replace(rawSvg, "")
            .replace("```", "")
            .replace("&nbsp;", " ", ignoreCase = true)

        val startIdx = cleanedInput.indexOf("<svg", ignoreCase = true)
        val endIdx = cleanedInput.lastIndexOf("</svg>", ignoreCase = true)
        require(startIdx >= 0 && endIdx > startIdx) {
            "A IA não retornou um desenho vetorial SVG completo."
        }
        var svg = cleanedInput.substring(startIdx, endIdx + "</svg>".length)
        svg = XML_DECLARATION_REGEX.replace(svg, "")
        svg = DOCTYPE_REGEX.replace(svg, "")
        svg = COMMENT_REGEX.replace(svg, "")
        svg = SCRIPT_TAG_REGEX.replace(svg, "")
        svg = FOREIGN_OBJ_REGEX.replace(svg, "")
        svg = STYLE_TAG_REGEX.replace(svg, "")
        svg = TEXT_TAG_REGEX.replace(svg, "")
        svg = TSPAN_TAG_REGEX.replace(svg, "")
        svg = SELF_CLOSING_IMAGE_REGEX.replace(svg, "")
        svg = IMAGE_TAG_REGEX.replace(svg, "")
        svg = EVENT_HANDLER_REGEX.replace(svg, "")
        svg = EXTERNAL_HREF_REGEX.replace(svg, "")
        svg = STRAY_AMPERSAND_REGEX.replace(svg, "&amp;")

        if (!svg.contains("http://www.w3.org/2000/svg", ignoreCase = true)) {
            svg = svg.replaceFirst(
                Regex("<svg\\b", RegexOption.IGNORE_CASE),
                "<svg xmlns=\"http://www.w3.org/2000/svg\""
            )
        }
        return svg.trim()
    }

    fun renderToBitmap(rawSvg: String, width: Int, height: Int): Bitmap {
        val cleanSvg = sanitizeSvg(rawSvg)
        val svg = SVG.getFromString(cleanSvg)
        if (svg.documentViewBox == null) {
            svg.setDocumentViewBox(0f, 0f, width.toFloat(), height.toFloat())
        }
        svg.documentWidth = width.toFloat()
        svg.documentHeight = height.toFloat()

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.rgb(255, 251, 244))
            svg.renderToCanvas(canvas)
            bitmap
        } catch (t: Throwable) {
            bitmap.recycle()
            throw t
        }
    }
}
