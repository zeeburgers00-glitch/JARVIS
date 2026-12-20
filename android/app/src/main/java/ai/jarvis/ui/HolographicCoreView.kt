package ai.jarvis.ui

import android.content.Context
import android.opengl.GLSurfaceView
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight OpenGL ES holographic core. Uses a shaded 3D sphere and two
 * rotating orbital rings; intentionally avoids heavyweight 3D dependencies.
 */
class HolographicCoreView(context: Context) : GLSurfaceView(context) {
    private val coreRenderer = CoreRenderer()
    init {
        setEGLContextClientVersion(2)
        setRenderer(coreRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
    }

    fun setMode(active: Boolean, thinking: Boolean, pulse: Boolean) {
        coreRenderer.setMode(active, thinking, pulse)
    }

    override fun onPause() {
        super.onPause()
    }

    private class CoreRenderer : Renderer {
        @Volatile private var active = false
        @Volatile private var thinking = false
        @Volatile private var pulse = false
        private var program = 0
        private var sphere: FloatBuffer? = null
        private var sphereCount = 0
        private var ring: FloatBuffer? = null
        private val projection = FloatArray(16)
        private val view = FloatArray(16)
        private val vp = FloatArray(16)
        private val model = FloatArray(16)
        private val mvp = FloatArray(16)
        private var positionHandle = 0
        private var normalHandle = 0
        private var matrixHandle = 0
        private var tintHandle = 0

        fun setMode(isActive: Boolean, isThinking: Boolean, isPulsing: Boolean) {
            active = isActive
            thinking = isThinking
            pulse = isPulsing
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glClearColor(0.015f, 0.035f, 0.075f, 1f)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            val vertex = """
                attribute vec3 aPosition;
                attribute vec3 aNormal;
                uniform mat4 uMvp;
                varying float vLight;
                void main() {
                    gl_Position = uMvp * vec4(aPosition, 1.0);
                    vec3 lightDir = normalize(vec3(-0.4, 0.7, 1.0));
                    vLight = 0.35 + 0.65 * max(dot(normalize(aNormal), lightDir), 0.0);
                }
            """.trimIndent()
            val fragment = """
                precision mediump float;
                uniform vec4 uTint;
                varying float vLight;
                void main() {
                    gl_FragColor = vec4(uTint.rgb * vLight, uTint.a);
                }
            """.trimIndent()
            program = linkProgram(vertex, fragment)
            positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
            normalHandle = GLES20.glGetAttribLocation(program, "aNormal")
            matrixHandle = GLES20.glGetUniformLocation(program, "uMvp")
            tintHandle = GLES20.glGetUniformLocation(program, "uTint")
            sphere = createSphere()
            sphereCount = sphere?.capacity()?.div(6) ?: 0
            ring = createRing()
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            GLES20.glViewport(0, 0, width, height)
            val ratio = width.toFloat() / height.coerceAtLeast(1)
            Matrix.frustumM(projection, 0, -ratio, ratio, -1f, 1f, 2f, 10f)
            Matrix.setLookAtM(view, 0, 0f, 0f, 4.2f, 0f, 0f, 0f, 0f, 1f, 0f)
            Matrix.multiplyMM(vp, 0, projection, 0, view, 0)
        }

        override fun onDrawFrame(gl: GL10?) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            GLES20.glUseProgram(program)
            val time = SystemClock.uptimeMillis() / 1000f
            val isThinking = thinking
            val tint = if (isThinking) floatArrayOf(0.72f, 0.58f, 1f, 1f)
                else if (active) floatArrayOf(0.25f, 0.92f, 1f, 1f)
                else floatArrayOf(0.24f, 0.72f, 0.95f, 0.92f)
            Matrix.setIdentityM(model, 0)
            val scale = if (pulse && (active || isThinking)) 1.035f else 1f
            Matrix.scaleM(model, 0, scale, scale, scale)
            Matrix.rotateM(model, 0, time * if (active || isThinking) 22f else 8f, 0f, 1f, 0f)
            drawMesh(sphere, sphereCount, GLES20.GL_TRIANGLES, tint, model)
            val ringBuffer = ring ?: return
            Matrix.setIdentityM(model, 0)
            Matrix.rotateM(model, 0, 62f, 1f, 0.25f, 0f)
            Matrix.rotateM(model, 0, time * 28f, 0f, 0f, 1f)
            drawMesh(ringBuffer, ringBuffer.capacity() / 6, GLES20.GL_LINE_LOOP, floatArrayOf(0.35f, 0.92f, 1f, 0.92f), model)
            Matrix.setIdentityM(model, 0)
            Matrix.rotateM(model, 0, -68f, 0.2f, 1f, 0f)
            Matrix.rotateM(model, 0, -time * 19f, 0f, 0f, 1f)
            drawMesh(ringBuffer, ringBuffer.capacity() / 6, GLES20.GL_LINE_LOOP, floatArrayOf(0.72f, 0.55f, 1f, 0.78f), model)
        }

        private fun drawMesh(buffer: FloatBuffer?, count: Int, mode: Int, tint: FloatArray, transform: FloatArray) {
            if (buffer == null) return
            Matrix.multiplyMM(mvp, 0, vp, 0, transform, 0)
            GLES20.glUniformMatrix4fv(matrixHandle, 1, false, mvp, 0)
            GLES20.glUniform4fv(tintHandle, 1, tint, 0)
            buffer.position(0)
            GLES20.glEnableVertexAttribArray(positionHandle)
            GLES20.glEnableVertexAttribArray(normalHandle)
            GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 24, buffer)
            buffer.position(3)
            GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 24, buffer)
            GLES20.glLineWidth(2f)
            GLES20.glDrawArrays(mode, 0, count)
            GLES20.glDisableVertexAttribArray(positionHandle)
            GLES20.glDisableVertexAttribArray(normalHandle)
        }

        private fun createSphere(): FloatBuffer {
            val data = ArrayList<Float>()
            val latitudes = 28
            val longitudes = 36
            for (lat in 0 until latitudes) {
                val lat0 = Math.PI * (-0.5 + lat.toDouble() / latitudes)
                val lat1 = Math.PI * (-0.5 + (lat + 1).toDouble() / latitudes)
                for (lon in 0 until longitudes) {
                    val lon0 = 2.0 * Math.PI * lon / longitudes
                    val lon1 = 2.0 * Math.PI * (lon + 1) / longitudes
                    val p0 = point(lat0, lon0); val p1 = point(lat1, lon0)
                    val p2 = point(lat1, lon1); val p3 = point(lat0, lon1)
                    addVertex(data, p0); addVertex(data, p1); addVertex(data, p2)
                    addVertex(data, p0); addVertex(data, p2); addVertex(data, p3)
                }
            }
            return floatBuffer(data)
        }

        private fun point(latitude: Double, longitude: Double): FloatArray {
            val x = (cos(latitude) * cos(longitude)).toFloat()
            val y = sin(latitude).toFloat()
            val z = (cos(latitude) * sin(longitude)).toFloat()
            return floatArrayOf(x * 0.58f, y * 0.58f, z * 0.58f, x, y, z)
        }

        private fun addVertex(target: MutableList<Float>, point: FloatArray) {
            point.forEach { target.add(it) }
        }

        private fun createRing(): FloatBuffer {
            val data = ArrayList<Float>()
            for (index in 0 until 160) {
                val angle = 2.0 * Math.PI * index / 160.0
                data.add((cos(angle) * 0.82).toFloat())
                data.add((sin(angle) * 0.82).toFloat())
                data.add(0f)
                data.add(0f); data.add(0f); data.add(1f)
            }
            return floatBuffer(data)
        }

        private fun floatBuffer(values: List<Float>): FloatBuffer {
            val buffer = ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            values.forEach { buffer.put(it) }
            buffer.position(0)
            return buffer
        }

        private fun linkProgram(vertexSource: String, fragmentSource: String): Int {
            val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
            val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
            return GLES20.glCreateProgram().also { id ->
                GLES20.glAttachShader(id, vertexShader)
                GLES20.glAttachShader(id, fragmentShader)
                GLES20.glLinkProgram(id)
            }
        }

        private fun compileShader(type: Int, source: String): Int {
            return GLES20.glCreateShader(type).also { shader ->
                GLES20.glShaderSource(shader, source)
                GLES20.glCompileShader(shader)
            }
        }
    }
}
