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
import androidx.compose.runtime.mutableStateOf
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
    val rotationZ = remember { mutableFloatStateOf(0f) }
    val scale = remember { mutableFloatStateOf(1f) }
    val primitive = remember { mutableStateOf("cube") }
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
        Text("Primitive: ${primitive.value.replaceFirstChar { it.uppercase() }} · Live preview · Rotate and scale the object",
            color = Color(0xFFB8C7DE), style = MaterialTheme.typography.bodySmall)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("cube", "pyramid").forEach { shape ->
                TextButton(onClick = { primitive.value = shape }, modifier = Modifier.weight(1f)) {
                    Text(if (primitive.value == shape) "✓ ${shape.replaceFirstChar { it.uppercase() }}" else shape.replaceFirstChar { it.uppercase() })
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("tetrahedron", "octahedron").forEach { shape ->
                TextButton(onClick = { primitive.value = shape }, modifier = Modifier.weight(1f)) {
                    Text(if (primitive.value == shape) "✓ ${shape.replaceFirstChar { it.uppercase() }}" else shape.replaceFirstChar { it.uppercase() })
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth().weight(1f),
            color = Color(0xFF101A2B),
            shape = RoundedCornerShape(22.dp)
        ) {
            Canvas(Modifier.fillMaxSize().padding(12.dp)) {
                val half = 0.82f * scale.floatValue
                val vertices = when (primitive.value) {
                    "pyramid" -> listOf(
                        floatArrayOf(-half, -half, -half), floatArrayOf(half, -half, -half),
                        floatArrayOf(half, -half, half), floatArrayOf(-half, -half, half),
                        floatArrayOf(0f, half * 1.55f, 0f)
                    )
                    "tetrahedron" -> listOf(
                        floatArrayOf(0f, half, 0f), floatArrayOf(-half, -half, half),
                        floatArrayOf(half, -half, half), floatArrayOf(0f, -half, -half)
                    )
                    "octahedron" -> listOf(
                        floatArrayOf(0f, half, 0f), floatArrayOf(0f, -half, 0f),
                        floatArrayOf(-half, 0f, 0f), floatArrayOf(half, 0f, 0f),
                        floatArrayOf(0f, 0f, half), floatArrayOf(0f, 0f, -half)
                    )
                    else -> listOf(
                        floatArrayOf(-half, -half, -half), floatArrayOf(half, -half, -half),
                        floatArrayOf(half, half, -half), floatArrayOf(-half, half, -half),
                        floatArrayOf(-half, -half, half), floatArrayOf(half, -half, half),
                        floatArrayOf(half, half, half), floatArrayOf(-half, half, half)
                    )
                }
                val rx = Math.toRadians(rotationX.floatValue.toDouble())
                val ry = Math.toRadians(rotationY.floatValue.toDouble())
                val rz = Math.toRadians(rotationZ.floatValue.toDouble())
                val projected = vertices.map { v ->
                    val y1 = v[1] * cos(rx).toFloat() - v[2] * sin(rx).toFloat()
                    val z1 = v[1] * sin(rx).toFloat() + v[2] * cos(rx).toFloat()
                    val x2 = v[0] * cos(ry).toFloat() + z1 * sin(ry).toFloat()
                    val z2 = -v[0] * sin(ry).toFloat() + z1 * cos(ry).toFloat()
                    val x3 = x2 * cos(rz).toFloat() - y1 * sin(rz).toFloat()
                    val y3 = x2 * sin(rz).toFloat() + y1 * cos(rz).toFloat()
                    val perspective = 2.8f / (2.8f + z2 * 0.28f)
                    Offset(
                        center.x + x3 * size.minDimension * 0.27f * perspective,
                        center.y + y3 * size.minDimension * 0.27f * perspective
                    )
                }
                val edges = when (primitive.value) {
                    "pyramid" -> listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0, 0 to 4, 1 to 4, 2 to 4, 3 to 4)
                    "tetrahedron" -> listOf(0 to 1, 0 to 2, 0 to 3, 1 to 2, 2 to 3, 3 to 1)
                    "octahedron" -> listOf(
                        0 to 2, 0 to 3, 0 to 4, 0 to 5,
                        1 to 2, 1 to 3, 1 to 4, 1 to 5,
                        2 to 4, 4 to 3, 3 to 5, 5 to 2
                    )
                    else -> listOf(
                        0 to 1, 1 to 2, 2 to 3, 3 to 0,
                        4 to 5, 5 to 6, 6 to 7, 7 to 4,
                        0 to 4, 1 to 5, 2 to 6, 3 to 7
                    )
                }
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
        Text("Rotation Z · ${rotationZ.floatValue.toInt()}°", color = Color.White)
        Slider(value = rotationZ.floatValue, onValueChange = { rotationZ.floatValue = it }, valueRange = 0f..360f)
        Text("Scale · ${"%.2f".format(scale.floatValue)}×", color = Color.White)
        Slider(value = scale.floatValue, onValueChange = { scale.floatValue = it }, valueRange = 0.45f..1.55f)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = {
                rotationX.floatValue = 22f
                rotationY.floatValue = 32f
                rotationZ.floatValue = 0f
                scale.floatValue = 1f
                primitive.value = "cube"
            }) { Text("Reset scene") }
            TextButton(onClick = {
                val scene = """{"primitive":"${primitive.value}","rotation_x":${rotationX.floatValue},"rotation_y":${rotationY.floatValue},"rotation_z":${rotationZ.floatValue},"scale":${scale.floatValue}}"""
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(ClipData.newPlainText("ORION 3D scene", scene))
                Toast.makeText(context, "Scene settings copied as JSON", Toast.LENGTH_SHORT).show()
            }) { Text("Export scene JSON") }
        }
        Spacer(Modifier.height(4.dp))
    }
}
