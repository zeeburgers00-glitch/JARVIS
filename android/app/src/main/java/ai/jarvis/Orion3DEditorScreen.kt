package ai.jarvis

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight interactive 3D primitive editor. Geometry is projected from
 * editable 3D vertices; no network assets or heavyweight model runtime required.
 */
@Composable
fun Orion3DEditorScreen(onBack: () -> Unit) {
    val rotationX = remember { mutableFloatStateOf(22f) }
    val rotationY = remember { mutableFloatStateOf(32f) }
    val scale = remember { mutableFloatStateOf(1f) }
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxSize()
            .background(Color(0xFF080D19))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Home") }
            Text("3D Scene Editor", style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
        Text("Primitive: cube · Live preview · Drag the sliders to rotate and scale",
            color = Color(0xFFB8C7DE), style = MaterialTheme.typography.bodySmall)
        Surface(
            modifier = Modifier.fillMaxWidth().weight(1f),
            color = Color(0xFF101A2B),
            shape = RoundedCornerShape(22.dp)
        ) {
            Canvas(Modifier.fillMaxSize().padding(12.dp)) {
                val half = 0.82f * scale.floatValue
                val vertices = listOf(
                    floatArrayOf(-half, -half, -half), floatArrayOf(half, -half, -half),
                    floatArrayOf(half, half, -half), floatArrayOf(-half, half, -half),
                    floatArrayOf(-half, -half, half), floatArrayOf(half, -half, half),
                    floatArrayOf(half, half, half), floatArrayOf(-half, half, half)
                )
                val rx = Math.toRadians(rotationX.floatValue.toDouble())
                val ry = Math.toRadians(rotationY.floatValue.toDouble())
                val projected = vertices.map { v ->
                    val y1 = v[1] * cos(rx).toFloat() - v[2] * sin(rx).toFloat()
                    val z1 = v[1] * sin(rx).toFloat() + v[2] * cos(rx).toFloat()
                    val x2 = v[0] * cos(ry).toFloat() + z1 * sin(ry).toFloat()
                    val z2 = -v[0] * sin(ry).toFloat() + z1 * cos(ry).toFloat()
                    val perspective = 2.8f / (2.8f + z2 * 0.28f)
                    Offset(
                        center.x + x2 * size.minDimension * 0.27f * perspective,
                        center.y + y1 * size.minDimension * 0.27f * perspective
                    )
                }
                val edges = listOf(
                    0 to 1, 1 to 2, 2 to 3, 3 to 0,
                    4 to 5, 5 to 6, 6 to 7, 7 to 4,
                    0 to 4, 1 to 5, 2 to 6, 3 to 7
                )
                edges.forEachIndexed { index, edge ->
                    drawLine(
                        color = if (index < 4) Color(0xFFFF4968) else Color(0xFF8CEBFF),
                        start = projected[edge.first],
                        end = projected[edge.second],
                        strokeWidth = 3.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                }
                projected.forEach {
                    drawCircle(Color(0xFFFFD6DE), radius = 4.dp.toPx(), center = it)
                }
                drawCircle(
                    color = Color(0x33FF3158),
                    radius = size.minDimension * 0.36f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
        Text("Rotation X · ${rotationX.floatValue.toInt()}°", color = Color.White)
        Slider(value = rotationX.floatValue, onValueChange = { rotationX.floatValue = it }, valueRange = 0f..360f)
        Text("Rotation Y · ${rotationY.floatValue.toInt()}°", color = Color.White)
        Slider(value = rotationY.floatValue, onValueChange = { rotationY.floatValue = it }, valueRange = 0f..360f)
        Text("Scale · ${"%.2f".format(scale.floatValue)}×", color = Color.White)
        Slider(value = scale.floatValue, onValueChange = { scale.floatValue = it }, valueRange = 0.45f..1.55f)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = {
                rotationX.floatValue = 22f
                rotationY.floatValue = 32f
                scale.floatValue = 1f
            }) { Text("Reset scene") }
            TextButton(onClick = {
                val scene = """{"primitive":"cube","rotation_x":${rotationX.floatValue},"rotation_y":${rotationY.floatValue},"scale":${scale.floatValue}}"""
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(ClipData.newPlainText("ORION 3D scene", scene))
                Toast.makeText(context, "Scene settings copied as JSON", Toast.LENGTH_SHORT).show()
            }) { Text("Export scene JSON") }
        }
        Spacer(Modifier.height(4.dp))
    }
}
