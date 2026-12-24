package com.confluxdata.storyshelf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Original vector scenes from the approved BookBunny preview, drawn at any display density. */
@Composable internal fun BookArtwork(kind: String, modifier: Modifier = Modifier, height: Dp = 172.dp) {
    val background = when (kind) {
        "mahabharata" -> Color(0xFFDCD6F7)
        "hanuman", "ramayana" -> Color(0xFFF1D2A4)
        "ganapati" -> Color(0xFFF5D5C3)
        "lamps" -> Color(0xFFEBD8BC)
        else -> Color(0xFFDDE6CF)
    }
    Canvas(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(22.dp)).background(background)) {
        val scale = minOf(size.width / 240f, size.height / 240f)
        withTransform({ translate((size.width - 240 * scale) / 2, (size.height - 240 * scale) / 2); scale(scale, scale, Offset.Zero) }) {
            drawCircle(Color(0xFFF6CF70), 36f, Offset(174f, 58f))
            shape("M-80 175Q45 108 110 157T320 146V270H-80Z", 0xFFC2CC9B)
            shape("M-80 211Q95 148 320 190V270H-80Z", 0xFF98B18B)
            when (kind) {
                "ramayana" -> {
                    shape("M48 164V104H125V164ZM43 105L87 60L131 105Z", 0xFFD99D64)
                    shape("M57 83H116L87 48Z", 0xFFE9B06B)
                    shape("M74 164V126A13 13 0 0 1 100 126V164Z", 0xFF966D4C)
                    shape("M144 72Q189 130 144 183M144 72V183", 0xFF5B7052, 5f)
                    shape("M123 134H195M186 127L196 134L186 141", 0xFF6D6D4E, 3f)
                }
                "mahabharata" -> {
                    shape("M47 139H149L137 108H67Z", 0xFFBD8C63)
                    listOf(67f, 134f).forEach { x ->
                        drawCircle(Color(0xFFF4D38B), 24f, Offset(x, 161f))
                        drawCircle(Color(0xFF986F50), 24f, Offset(x, 161f), style = Stroke(5f))
                        drawLine(Color(0xFF986F50), Offset(x, 140f), Offset(x, 182f), 3f)
                        drawLine(Color(0xFF986F50), Offset(x - 21, 161f), Offset(x + 21, 161f), 3f)
                    }
                    shape("M88 109V66L130 78L88 90", 0xFF986F50, 3f)
                }
                "hanuman" -> {
                    shape("M145 182Q190 185 180 151Q175 136 161 143", 0xFF986B4E, 10f)
                    oval(84f, 124f, 76f, 80f, 0xFFDF7E53)
                    drawCircle(Color(0xFFB98457), 17f, Offset(85f, 97f)); drawCircle(Color(0xFFB98457), 17f, Offset(161f, 97f))
                    oval(82f, 56f, 82f, 84f, 0xFFB98457); oval(91f, 83f, 64f, 52f, 0xFFF5D4AA)
                    shape("M94 67L102 45L123 54L144 45L153 67Z", 0xFFE3B64F)
                    drawCircle(Color(0xFF384735), 3f, Offset(112f, 100f)); drawCircle(Color(0xFF384735), 3f, Offset(137f, 100f))
                    shape("M116 118Q125 126 133 117M121 77V87M126 77V87", 0xFF805943, 2.5f)
                    shape("M97 159L72 154M147 158L169 145M114 193L106 217M136 193L144 217", 0xFFB98457, 12f)
                }
                "ganapati" -> {
                    oval(72f, 137f, 98f, 78f, 0xFFDF9765)
                    oval(43f, 66f, 62f, 76f, 0xFFE5A18A); oval(138f, 66f, 62f, 76f, 0xFFE5A18A)
                    oval(81f, 63f, 80f, 90f, 0xFFEDB59A)
                    shape("M120 120Q115 156 132 155Q145 154 144 140", 0xFFEDB59A, 17f)
                    shape("M91 70L100 45L121 53L142 45L152 70Z", 0xFFE5B84B)
                    shape("M103 105Q108 100 113 105M131 105Q136 100 141 105M121 82V92", 0xFF755844, 3f)
                    shape("M84 166L68 158M160 166L172 152", 0xFFEDB59A, 14f)
                    shape("M162 150L171 134L181 150Z", 0xFFF4CF76)
                }
                "lamps" -> {
                    drawCircle(Color(0xFFF6DFA0), 65f, Offset(122f, 101f))
                    shape("M75 149H173Q163 192 124 192Q86 192 75 149Z", 0xFFC77F53)
                    oval(75f, 141f, 98f, 18f, 0xFFA76C4D)
                    shape("M124 143Q90 114 124 77Q157 120 124 143Z", 0xFFECAD45)
                    shape("M124 143Q106 126 124 105Q140 127 124 143Z", 0xFFFFF1B0)
                }
                "crow" -> {
                    shape("M122 124H170L161 142L169 189Q145 204 120 189L129 142Z", 0xFFC28058)
                    oval(121f, 120f, 50f, 12f, 0xFF805D4E); oval(129f, 124f, 34f, 6f, 0xFF8DAFAF)
                    oval(64f, 115f, 50f, 66f, 0xFF354951); drawCircle(Color(0xFF354951), 19f, Offset(96f, 119f))
                    shape("M111 119L130 126L111 132Z", 0xFFB98C4F)
                    drawCircle(Color(0xFFFFF8EE), 3f, Offset(103f, 115f))
                    shape("M80 175V192M94 177V192M66 155L50 180L75 171", 0xFF354951, 4f)
                    drawCircle(Color(0xFF9C927C), 6f, Offset(179f, 197f))
                }
                "duck" -> {
                    oval(30f, 176f, 185f, 30f, 0xFF8DB8BE); oval(68f, 130f, 101f, 53f, 0xFFF5D36D)
                    drawCircle(Color(0xFFF5D36D), 27f, Offset(147f, 119f))
                    shape("M170 116L194 124L170 133Z", 0xFFD58B56)
                    drawCircle(Color(0xFF354936), 3f, Offset(154f, 113f))
                    shape("M84 146Q107 174 129 147", 0xFFD5AE54, 3f)
                }
                "rabbit" -> {
                    oval(78f, 117f, 80f, 83f, 0xFFECE2CB)
                    shape("M103 113Q82 46 97 46Q115 45 119 107M131 109Q133 45 148 49Q164 52 148 117", 0xFFECE2CB, 15f)
                    drawCircle(Color(0xFF354936), 3f, Offset(140f, 140f))
                    shape("M145 152Q137 160 129 154", 0xFF986B4E, 2f)
                    oval(72f, 187f, 101f, 25f, 0xFF9CAF92)
                }
                else -> {
                    oval(54f, 127f, 90f, 64f, 0xFF8FA37C)
                    shape("M66 152Q95 111 133 152Z", 0xFFB5BC85)
                    drawCircle(Color(0xFFB5BC85), 17f, Offset(147f, 162f))
                    drawCircle(Color(0xFF354936), 3f, Offset(152f, 157f))
                    shape("M67 181L59 196M123 180L131 195", 0xFF81986F, 10f)
                }
            }
        }
    }
}
private fun DrawScope.shape(data: String, color: Long, stroke: Float = 0f) {
    val path = PathParser().parsePathString(data).toPath()
    if (stroke > 0) drawPath(path, Color(color), style = Stroke(stroke, cap = StrokeCap.Round)) else drawPath(path, Color(color))
}
private fun DrawScope.oval(x: Float, y: Float, width: Float, height: Float, color: Long) =
    drawOval(Color(color), Offset(x, y), Size(width, height))
