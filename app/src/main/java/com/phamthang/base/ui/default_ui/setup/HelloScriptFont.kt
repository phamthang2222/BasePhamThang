package com.phamthang.base.ui.default_ui.setup

import android.content.res.Resources
import android.graphics.Path
import com.phamthang.base.R
import org.json.JSONObject

/**
 * Font viết tay một nét (EMS Allure, SIL OFL) cho chữ "Hello" kiểu iOS.
 * Mỗi chữ cái là các nét bút (polyline) theo thứ tự viết; ở đây nối lại bằng đường cong mềm.
 * Chỉ có chữ Latin (kể cả dấu Latin-1 như á, à, ó, ñ); ngôn ngữ khác dùng chế độ viền chữ.
 */
internal object HelloScriptFont {

    private class Glyph(val advance: Float, val strokes: List<FloatArray>)

    @Volatile
    private var glyphs: Map<Char, Glyph>? = null

    /**
     * Đường nét của cả chữ theo đơn vị font (1000/em), trục y hướng xuống, đường chân chữ ở y = 0.
     * Trả null nếu có ký tự font không hỗ trợ.
     */
    fun buildPath(resources: Resources, text: String): Path? {
        val table = load(resources)
        if (text.isBlank()) return null
        val path = Path()
        var penX = 0f
        for (char in text) {
            val glyph = table[char] ?: return null
            glyph.strokes.forEach { points -> addSmoothStroke(path, points, penX) }
            penX += glyph.advance
        }
        return path
    }

    private fun load(resources: Resources): Map<Char, Glyph> {
        glyphs?.let { return it }
        val json = resources.openRawResource(R.raw.hello_script_glyphs)
            .bufferedReader().use { it.readText() }
        val glyphObject = JSONObject(json).getJSONObject("glyphs")
        val result = HashMap<Char, Glyph>(glyphObject.length())
        glyphObject.keys().forEach { key ->
            val char = key.singleOrNull() ?: return@forEach
            val item = glyphObject.getJSONObject(key)
            val strokesJson = item.getJSONArray("s")
            val strokes = List(strokesJson.length()) { index ->
                val numbers = strokesJson.getJSONArray(index)
                FloatArray(numbers.length()) { numbers.getDouble(it).toFloat() }
            }
            result[char] = Glyph(item.getDouble("a").toFloat(), strokes)
        }
        glyphs = result
        return result
    }

    /** Nối các điểm của một nét bằng spline Catmull-Rom (đổi sang Bézier bậc 3) để nét bút mềm. */
    private fun addSmoothStroke(path: Path, points: FloatArray, offsetX: Float) {
        val count = points.size / 2
        if (count == 0) return
        fun x(i: Int) = points[i.coerceIn(0, count - 1) * 2] + offsetX
        fun y(i: Int) = -points[i.coerceIn(0, count - 1) * 2 + 1]
        path.moveTo(x(0), y(0))
        if (count == 1) {
            path.lineTo(x(0), y(0))
            return
        }
        for (i in 0 until count - 1) {
            path.cubicTo(
                x(i) + (x(i + 1) - x(i - 1)) / SMOOTHING,
                y(i) + (y(i + 1) - y(i - 1)) / SMOOTHING,
                x(i + 1) - (x(i + 2) - x(i)) / SMOOTHING,
                y(i + 1) - (y(i + 2) - y(i)) / SMOOTHING,
                x(i + 1),
                y(i + 1),
            )
        }
    }

    private const val SMOOTHING = 6f
}
