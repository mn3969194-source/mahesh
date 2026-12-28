package com.example.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class VoxelRenderer(
    private val engine: VoxelEngine,
    private val atlasBundle: TextureAtlas.AtlasBundle
) : GLSurfaceView.Renderer {

    private var worldProgram = 0
    private var colorProgram = 0
    private var spriteProgram = 0

    // World shader handles
    private var wMvp = 0
    private var wTex = 0
    private var wFogColor = 0
    private var wFogNear = 0
    private var wFogFar = 0
    private var wLightLevel = 0
    private var wAlpha = 0
    private var wPos = 0
    private var wUv = 0
    private var wShade = 0
    private var wEmissive = 0

    // Solid color shader handles
    private var cMvp = 0
    private var cColor = 0
    private var cFogColor = 0
    private var cFogNear = 0
    private var cFogFar = 0
    private var cLightLevel = 0
    private var cEmissive = 0
    private var cPos = 0
    private var cNormal = 0

    // Sprite (name tag billboard) shader handles
    private var sMvp = 0
    private var sTex = 0
    private var sPos = 0
    private var sUv = 0

    private var atlasTexId = 0

    // VBOs for world mesh
    private var opaqueVbo = 0
    private var opaqueVertCount = 0
    private var transVbo = 0
    private var transVertCount = 0

    // Shared geometry buffers
    private lateinit var unitCubeBuf: FloatBuffer
    private lateinit var octaBuf: FloatBuffer
    private lateinit var outlineBuf: FloatBuffer
    private lateinit var quadBuf: FloatBuffer

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val childMatrix = FloatArray(16)

    // Cached name tag textures for friend avatars
    private val nameTagTextures = mutableMapOf<Long, Int>()

    private var lastFrameNanos = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glFrontFace(GLES20.GL_CCW)

        worldProgram = buildProgram(WORLD_VERT, WORLD_FRAG)
        wMvp = GLES20.glGetUniformLocation(worldProgram, "uMvp")
        wTex = GLES20.glGetUniformLocation(worldProgram, "uTex")
        wFogColor = GLES20.glGetUniformLocation(worldProgram, "uFogColor")
        wFogNear = GLES20.glGetUniformLocation(worldProgram, "uFogNear")
        wFogFar = GLES20.glGetUniformLocation(worldProgram, "uFogFar")
        wLightLevel = GLES20.glGetUniformLocation(worldProgram, "uLightLevel")
        wAlpha = GLES20.glGetUniformLocation(worldProgram, "uAlpha")
        wPos = GLES20.glGetAttribLocation(worldProgram, "aPos")
        wUv = GLES20.glGetAttribLocation(worldProgram, "aUv")
        wShade = GLES20.glGetAttribLocation(worldProgram, "aShade")
        wEmissive = GLES20.glGetAttribLocation(worldProgram, "aEmissive")

        colorProgram = buildProgram(COLOR_VERT, COLOR_FRAG)
        cMvp = GLES20.glGetUniformLocation(colorProgram, "uMvp")
        cColor = GLES20.glGetUniformLocation(colorProgram, "uColor")
        cFogColor = GLES20.glGetUniformLocation(colorProgram, "uFogColor")
        cFogNear = GLES20.glGetUniformLocation(colorProgram, "uFogNear")
        cFogFar = GLES20.glGetUniformLocation(colorProgram, "uFogFar")
        cLightLevel = GLES20.glGetUniformLocation(colorProgram, "uLightLevel")
        cEmissive = GLES20.glGetUniformLocation(colorProgram, "uEmissive")
        cPos = GLES20.glGetAttribLocation(colorProgram, "aPos")
        cNormal = GLES20.glGetAttribLocation(colorProgram, "aNormal")

        spriteProgram = buildProgram(SPRITE_VERT, SPRITE_FRAG)
        sMvp = GLES20.glGetUniformLocation(spriteProgram, "uMvp")
        sTex = GLES20.glGetUniformLocation(spriteProgram, "uTex")
        sPos = GLES20.glGetAttribLocation(spriteProgram, "aPos")
        sUv = GLES20.glGetAttribLocation(spriteProgram, "aUv")

        atlasTexId = uploadBitmapTexture(atlasBundle.atlasBitmap, nearest = true)
        nameTagTextures.clear()

        val vbos = IntArray(2)
        GLES20.glGenBuffers(2, vbos, 0)
        opaqueVbo = vbos[0]
        transVbo = vbos[1]

        unitCubeBuf = makeUnitCubeBuffer()
        octaBuf = makeOctahedronBuffer()
        outlineBuf = makeOutlineBuffer()
        quadBuf = makeBillboardQuadBuffer()

        // Ensure initial mesh is uploaded immediately on surface creation
        val initialMesh = engine.pendingMesh ?: VoxelMeshBuilder.build(engine.world)
        engine.pendingMesh = null
        uploadWorldMesh(initialMesh)

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 70f, aspect, 0.08f, 150f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
        lastFrameNanos = now

        engine.step(dt)

        val pending = engine.pendingMesh
        if (pending != null) {
            engine.pendingMesh = null
            uploadWorldMesh(pending)
        }

        val night = engine.nightMode
        val fogR = if (night) 0.035f else 0.56f
        val fogG = if (night) 0.055f else 0.76f
        val fogB = if (night) 0.149f else 0.93f
        val fogNear = if (night) 24f else 48f
        val fogFar = if (night) 78f else 120f
        val lightLevel = if (night) 0.42f else 1.0f

        GLES20.glClearColor(fogR, fogG, fogB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val p = engine.player
        val ex = p.x
        val ey = p.y + WorldConst.EYE
        val ez = p.z
        val cp = cos(p.pitch)
        val dx = -sin(p.yaw) * cp
        val dy = sin(p.pitch)
        val dz = -cos(p.yaw) * cp

        Matrix.setLookAtM(viewMatrix, 0, ex, ey, ez, ex + dx, ey + dy, ez + dz, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 1. Opaque voxel world
        if (opaqueVertCount > 0) {
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glDepthMask(true)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            drawWorldMesh(opaqueVbo, opaqueVertCount, fogR, fogG, fogB, fogNear, fogFar, lightLevel, 1f)
        }

        // 2. NPCs, Friends, Crystals, Particles (solid color shader)
        GLES20.glUseProgram(colorProgram)
        GLES20.glUniform3f(cFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(cFogNear, fogNear)
        GLES20.glUniform1f(cFogFar, fogFar)
        GLES20.glUniform1f(cLightLevel, lightLevel)

        for (npc in engine.npcs) drawCharacter(npc)
        for (friend in engine.friends) drawCharacter(friend)
        drawCrystals(engine.elapsedTime())
        drawParticles()

        // 3. Translucent voxel world (glass & water)
        if (transVertCount > 0) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            drawWorldMesh(transVbo, transVertCount, fogR, fogG, fogB, fogNear, fogFar, lightLevel, 0.85f)
            GLES20.glDepthMask(true)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // 4. Target block wireframe outline
        val hit = engine.targetHit
        if (hit != null && engine.activeInput) {
            drawOutline(hit.x.toFloat(), hit.y.toFloat(), hit.z.toFloat(), fogR, fogG, fogB, fogNear, fogFar)
        }

        // 5. Floating name tag billboards for friend avatars
        if (engine.friends.isNotEmpty()) {
            drawFriendNameTags(p.yaw)
        }

        // 6. Held 3D Axe viewmodel (camera space)
        val item = HOTBAR_ITEMS.getOrNull(engine.selectedSlot)
        if (item is HotbarItem.Axe) {
            drawHeldAxe(item.def, lightLevel, fogR, fogG, fogB)
        }
    }

    private fun uploadWorldMesh(mesh: VoxelMeshBuilder.MeshData) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, opaqueVbo)
        mesh.opaqueBuffer.position(0)
        GLES20.glBufferData(
            GLES20.GL_ARRAY_BUFFER,
            mesh.opaqueVertexCount * VoxelMeshBuilder.STRIDE_BYTES,
            mesh.opaqueBuffer,
            GLES20.GL_STATIC_DRAW
        )
        opaqueVertCount = mesh.opaqueVertexCount

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, transVbo)
        mesh.translucentBuffer.position(0)
        GLES20.glBufferData(
            GLES20.GL_ARRAY_BUFFER,
            mesh.translucentVertexCount * VoxelMeshBuilder.STRIDE_BYTES,
            mesh.translucentBuffer,
            GLES20.GL_STATIC_DRAW
        )
        transVertCount = mesh.translucentVertexCount
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun drawWorldMesh(
        vbo: Int,
        vertCount: Int,
        fogR: Float,
        fogG: Float,
        fogB: Float,
        fogNear: Float,
        fogFar: Float,
        lightLevel: Float,
        alpha: Float
    ) {
        GLES20.glUseProgram(worldProgram)
        GLES20.glUniformMatrix4fv(wMvp, 1, false, vpMatrix, 0)
        GLES20.glUniform3f(wFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(wFogNear, fogNear)
        GLES20.glUniform1f(wFogFar, fogFar)
        GLES20.glUniform1f(wLightLevel, lightLevel)
        GLES20.glUniform1f(wAlpha, alpha)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, atlasTexId)
        GLES20.glUniform1i(wTex, 0)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        val stride = VoxelMeshBuilder.STRIDE_BYTES
        GLES20.glEnableVertexAttribArray(wPos)
        GLES20.glVertexAttribPointer(wPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glEnableVertexAttribArray(wUv)
        GLES20.glVertexAttribPointer(wUv, 2, GLES20.GL_FLOAT, false, stride, 12)
        GLES20.glEnableVertexAttribArray(wShade)
        GLES20.glVertexAttribPointer(wShade, 1, GLES20.GL_FLOAT, false, stride, 20)
        GLES20.glEnableVertexAttribArray(wEmissive)
        GLES20.glVertexAttribPointer(wEmissive, 1, GLES20.GL_FLOAT, false, stride, 24)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertCount)

        GLES20.glDisableVertexAttribArray(wPos)
        GLES20.glDisableVertexAttribArray(wUv)
        GLES20.glDisableVertexAttribArray(wShade)
        GLES20.glDisableVertexAttribArray(wEmissive)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun drawColorCube(
        parent: FloatArray,
        tx: Float,
        ty: Float,
        tz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        colorInt: Int,
        emissive: Float = 0f,
        rotXDeg: Float = 0f,
        pivotY: Float = 0f
    ) {
        System.arraycopy(parent, 0, childMatrix, 0, 16)
        Matrix.translateM(childMatrix, 0, tx, ty, tz)
        if (rotXDeg != 0f) {
            Matrix.rotateM(childMatrix, 0, rotXDeg, 1f, 0f, 0f)
        }
        if (pivotY != 0f) {
            Matrix.translateM(childMatrix, 0, 0f, pivotY, 0f)
        }
        Matrix.scaleM(childMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, childMatrix, 0)

        GLES20.glUniformMatrix4fv(cMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(cEmissive, emissive)
        GLES20.glUniform4f(
            cColor,
            Color.red(colorInt) / 255f,
            Color.green(colorInt) / 255f,
            Color.blue(colorInt) / 255f,
            1f
        )

        unitCubeBuf.position(0)
        GLES20.glEnableVertexAttribArray(cPos)
        GLES20.glVertexAttribPointer(cPos, 3, GLES20.GL_FLOAT, false, 24, unitCubeBuf)
        unitCubeBuf.position(3)
        GLES20.glEnableVertexAttribArray(cNormal)
        GLES20.glVertexAttribPointer(cNormal, 3, GLES20.GL_FLOAT, false, 24, unitCubeBuf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }

    private fun drawCharacter(a: ActorEntity) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, a.x, a.y, a.z)
        Matrix.rotateM(modelMatrix, 0, (a.dir * 180f / PI.toFloat()), 0f, 1f, 0f)

        val swingDeg = if (a.walking) sin(a.animTime * 7f) * 38f else 0f

        // Torso
        drawColorCube(modelMatrix, 0f, 1.05f, 0f, 0.5f, 0.7f, 0.28f, a.shirt)
        // Head
        drawColorCube(modelMatrix, 0f, 1.63f, 0f, 0.45f, 0.45f, 0.45f, a.skin)
        // Hair/Hat
        drawColorCube(modelMatrix, 0f, 1.90f, 0f, 0.47f, 0.12f, 0.47f, a.hair)
        // Eyes
        drawColorCube(modelMatrix, -0.1f, 1.66f, 0.23f, 0.08f, 0.07f, 0.02f, 0xFF222222.toInt())
        drawColorCube(modelMatrix, 0.1f, 1.66f, 0.23f, 0.08f, 0.07f, 0.02f, 0xFF222222.toInt())
        // Arms
        drawColorCube(modelMatrix, -0.37f, 1.38f, 0f, 0.2f, 0.65f, 0.22f, a.skin, rotXDeg = -swingDeg, pivotY = -0.325f)
        drawColorCube(modelMatrix, 0.37f, 1.38f, 0f, 0.2f, 0.65f, 0.22f, a.skin, rotXDeg = swingDeg, pivotY = -0.325f)
        // Legs
        drawColorCube(modelMatrix, -0.13f, 0.70f, 0f, 0.22f, 0.70f, 0.22f, a.pants, rotXDeg = swingDeg, pivotY = -0.35f)
        drawColorCube(modelMatrix, 0.13f, 0.70f, 0f, 0.22f, 0.70f, 0.22f, a.pants, rotXDeg = -swingDeg, pivotY = -0.35f)
    }

    private fun drawCrystals(time: Float) {
        GLES20.glEnableVertexAttribArray(cPos)
        GLES20.glEnableVertexAttribArray(cNormal)
        octaBuf.position(0)
        GLES20.glVertexAttribPointer(cPos, 3, GLES20.GL_FLOAT, false, 24, octaBuf)
        octaBuf.position(3)
        GLES20.glVertexAttribPointer(cNormal, 3, GLES20.GL_FLOAT, false, 24, octaBuf)
        GLES20.glUniform1f(cEmissive, 0.9f)

        for (c in engine.crystals) {
            Matrix.setIdentityM(modelMatrix, 0)
            val bob = sin(time * 3f + c.phase) * 0.12f
            Matrix.translateM(modelMatrix, 0, c.x, c.y + bob, c.z)
            Matrix.rotateM(modelMatrix, 0, ((time * 1.7f + c.phase) * 57.2958f), 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.23f, 0.39f, 0.23f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

            GLES20.glUniformMatrix4fv(cMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(
                cColor,
                Color.red(c.colorInt) / 255f,
                Color.green(c.colorInt) / 255f,
                Color.blue(c.colorInt) / 255f,
                1f
            )
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 24)
        }
    }

    private fun drawParticles() {
        if (engine.particles.isEmpty()) return
        for (pt in engine.particles) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, pt.x, pt.y, pt.z)
            Matrix.rotateM(modelMatrix, 0, pt.rotX * 57.2958f, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, pt.rotY * 57.2958f, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.14f, 0.14f, 0.14f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

            GLES20.glUniformMatrix4fv(cMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform1f(cEmissive, 0.15f)
            GLES20.glUniform4f(
                cColor,
                Color.red(pt.colorInt) / 255f,
                Color.green(pt.colorInt) / 255f,
                Color.blue(pt.colorInt) / 255f,
                1f
            )
            unitCubeBuf.position(0)
            GLES20.glVertexAttribPointer(cPos, 3, GLES20.GL_FLOAT, false, 24, unitCubeBuf)
            unitCubeBuf.position(3)
            GLES20.glVertexAttribPointer(cNormal, 3, GLES20.GL_FLOAT, false, 24, unitCubeBuf)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
        }
    }

    private fun drawOutline(x: Float, y: Float, z: Float, fogR: Float, fogG: Float, fogB: Float, fogNear: Float, fogFar: Float) {
        GLES20.glUseProgram(colorProgram)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x + 0.5f, y + 0.5f, z + 0.5f)
        Matrix.scaleM(modelMatrix, 0, 1.008f, 1.008f, 1.008f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(cMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(cFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(cFogNear, fogNear)
        GLES20.glUniform1f(cFogFar, fogFar)
        GLES20.glUniform1f(cLightLevel, 1f)
        GLES20.glUniform1f(cEmissive, 1f)
        GLES20.glUniform4f(cColor, 0f, 0f, 0f, 0.9f)

        outlineBuf.position(0)
        GLES20.glEnableVertexAttribArray(cPos)
        GLES20.glVertexAttribPointer(cPos, 3, GLES20.GL_FLOAT, false, 12, outlineBuf)
        GLES20.glDisableVertexAttribArray(cNormal)
        GLES20.glLineWidth(3.0f)
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, 24)
    }

    private fun drawFriendNameTags(playerYaw: Float) {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(spriteProgram)

        for (f in engine.friends) {
            val texId = nameTagTextures.getOrPut(f.id) {
                uploadBitmapTexture(makeNameTagBitmap(f.name, f.accentHex), nearest = false)
            }
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, f.x, f.y + 2.38f, f.z)
            Matrix.rotateM(modelMatrix, 0, (playerYaw * 57.2958f), 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 1.85f, 0.46f, 1f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

            GLES20.glUniformMatrix4fv(sMvp, 1, false, mvpMatrix, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glUniform1i(sTex, 0)

            quadBuf.position(0)
            GLES20.glEnableVertexAttribArray(sPos)
            GLES20.glVertexAttribPointer(sPos, 3, GLES20.GL_FLOAT, false, 20, quadBuf)
            quadBuf.position(3)
            GLES20.glEnableVertexAttribArray(sUv)
            GLES20.glVertexAttribPointer(sUv, 2, GLES20.GL_FLOAT, false, 20, quadBuf)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        }

        GLES20.glDisableVertexAttribArray(sPos)
        GLES20.glDisableVertexAttribArray(sUv)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawHeldAxe(axe: AxeDef, lightLevel: Float, fogR: Float, fogG: Float, fogB: Float) {
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(colorProgram)
        GLES20.glUniform3f(cFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(cFogNear, 20f)
        GLES20.glUniform1f(cFogFar, 50f)
        GLES20.glUniform1f(cLightLevel, lightLevel.coerceAtLeast(0.75f))

        val s = sin(engine.swingT * PI.toFloat())
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.42f, -0.34f - s * 0.08f, -0.62f)
        Matrix.rotateM(modelMatrix, 0, 9f - s * 66f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, 26f, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, -12f + s * 20f, 0f, 0f, 1f)

        fun drawAxePart(tx: Float, ty: Float, tz: Float, sx: Float, sy: Float, sz: Float, col: Int) {
            System.arraycopy(modelMatrix, 0, childMatrix, 0, 16)
            Matrix.translateM(childMatrix, 0, tx, ty, tz)
            Matrix.scaleM(childMatrix, 0, sx, sy, sz)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, childMatrix, 0)

            GLES20.glUniformMatrix4fv(cMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform1f(cEmissive, 0.2f)
            GLES20.glUniform4f(
                cColor,
                Color.red(col) / 255f,
                Color.green(col) / 255f,
                Color.blue(col) / 255f,
                1f
            )
            unitCubeBuf.position(0)
            GLES20.glEnableVertexAttribArray(cPos)
            GLES20.glVertexAttribPointer(cPos, 3, GLES20.GL_FLOAT, false, 24, unitCubeBuf)
            unitCubeBuf.position(3)
            GLES20.glEnableVertexAttribArray(cNormal)
            GLES20.glVertexAttribPointer(cNormal, 3, GLES20.GL_FLOAT, false, 24, unitCubeBuf)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
        }

        // Wooden handle
        drawAxePart(0f, 0.02f, 0f, 0.055f, 0.48f, 0.055f, 0xFF7A4E26.toInt())
        // Axe blade head & counter edge
        drawAxePart(-0.08f, 0.19f, 0f, 0.18f, 0.16f, 0.06f, axe.colorInt)
        drawAxePart(0.055f, 0.20f, 0f, 0.08f, 0.09f, 0.06f, axe.colorInt)
    }

    private fun makeNameTagBitmap(name: String, accentHex: String): Bitmap {
        val bmp = Bitmap.createBitmap(256, 64, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(205, 10, 14, 26)
            style = Paint.Style.FILL
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = parseColorHex(accentHex, Color.parseColor("#9ce27a"))
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val r = RectF(16f, 10f, 240f, 54f)
        c.drawRoundRect(r, 14f, 14f, bg)
        c.drawRoundRect(r, 14f, 14f, stroke)

        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val fm = text.fontMetrics
        val baseline = r.centerY() - (fm.ascent + fm.descent) / 2f
        c.drawText(name.ifBlank { "Friend" }.take(14), r.centerX(), baseline, text)
        return bmp
    }

    private fun uploadBitmapTexture(bitmap: Bitmap, nearest: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        val filter = if (nearest) GLES20.GL_NEAREST else GLES20.GL_LINEAR
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, filter)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, filter)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        return ids[0]
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    private fun buildProgram(vert: String, frag: String): Int {
        val v = compileShader(GLES20.GL_VERTEX_SHADER, vert)
        val f = compileShader(GLES20.GL_FRAGMENT_SHADER, frag)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, v)
        GLES20.glAttachShader(prog, f)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun floatBuf(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(data)
            position(0)
        }

    private fun makeUnitCubeBuffer(): FloatBuffer = floatBuf(
        floatArrayOf(
            // +X
            0.5f, -0.5f, 0.5f, 1f, 0f, 0f,   0.5f, -0.5f, -0.5f, 1f, 0f, 0f,  0.5f, 0.5f, -0.5f, 1f, 0f, 0f,
            0.5f, -0.5f, 0.5f, 1f, 0f, 0f,   0.5f, 0.5f, -0.5f, 1f, 0f, 0f,   0.5f, 0.5f, 0.5f, 1f, 0f, 0f,
            // -X
            -0.5f, -0.5f, -0.5f, -1f, 0f, 0f, -0.5f, -0.5f, 0.5f, -1f, 0f, 0f, -0.5f, 0.5f, 0.5f, -1f, 0f, 0f,
            -0.5f, -0.5f, -0.5f, -1f, 0f, 0f, -0.5f, 0.5f, 0.5f, -1f, 0f, 0f,  -0.5f, 0.5f, -0.5f, -1f, 0f, 0f,
            // +Y
            -0.5f, 0.5f, 0.5f, 0f, 1f, 0f,   0.5f, 0.5f, 0.5f, 0f, 1f, 0f,    0.5f, 0.5f, -0.5f, 0f, 1f, 0f,
            -0.5f, 0.5f, 0.5f, 0f, 1f, 0f,   0.5f, 0.5f, -0.5f, 0f, 1f, 0f,   -0.5f, 0.5f, -0.5f, 0f, 1f, 0f,
            // -Y
            -0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0.5f, -0.5f, 0.5f, 0f, -1f, 0f,
            -0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0.5f, -0.5f, 0.5f, 0f, -1f, 0f, -0.5f, -0.5f, 0.5f, 0f, -1f, 0f,
            // +Z
            -0.5f, -0.5f, 0.5f, 0f, 0f, 1f,  0.5f, -0.5f, 0.5f, 0f, 0f, 1f,   0.5f, 0.5f, 0.5f, 0f, 0f, 1f,
            -0.5f, -0.5f, 0.5f, 0f, 0f, 1f,  0.5f, 0.5f, 0.5f, 0f, 0f, 1f,    -0.5f, 0.5f, 0.5f, 0f, 0f, 1f,
            // -Z
            0.5f, -0.5f, -0.5f, 0f, 0f, -1f, -0.5f, -0.5f, -0.5f, 0f, 0f, -1f, -0.5f, 0.5f, -0.5f, 0f, 0f, -1f,
            0.5f, -0.5f, -0.5f, 0f, 0f, -1f, -0.5f, 0.5f, -0.5f, 0f, 0f, -1f, 0.5f, 0.5f, -0.5f, 0f, 0f, -1f
        )
    )

    private fun makeOctahedronBuffer(): FloatBuffer {
        val top = floatArrayOf(0f, 1f, 0f)
        val bot = floatArrayOf(0f, -1f, 0f)
        val r0 = floatArrayOf(1f, 0f, 0f)
        val r1 = floatArrayOf(0f, 0f, -1f)
        val r2 = floatArrayOf(-1f, 0f, 0f)
        val r3 = floatArrayOf(0f, 0f, 1f)
        val list = mutableListOf<Float>()
        fun tri(a: FloatArray, b: FloatArray, c: FloatArray) {
            val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
            val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
            val nx = uy * vz - uz * vy
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx
            val len = kotlin.math.sqrt((nx * nx + ny * ny + nz * nz).toDouble()).toFloat().coerceAtLeast(1e-5f)
            for (pt in arrayOf(a, b, c)) {
                list.add(pt[0]); list.add(pt[1]); list.add(pt[2])
                list.add(nx / len); list.add(ny / len); list.add(nz / len)
            }
        }
        tri(top, r3, r0); tri(top, r0, r1); tri(top, r1, r2); tri(top, r2, r3)
        tri(bot, r0, r3); tri(bot, r1, r0); tri(bot, r2, r1); tri(bot, r3, r2)
        return floatBuf(list.toFloatArray())
    }

    private fun makeOutlineBuffer(): FloatBuffer {
        val h = 0.5f
        return floatBuf(
            floatArrayOf(
                -h, -h, -h,  h, -h, -h,   h, -h, -h,  h, -h,  h,
                 h, -h,  h, -h, -h,  h,  -h, -h,  h, -h, -h, -h,
                -h,  h, -h,  h,  h, -h,   h,  h, -h,  h,  h,  h,
                 h,  h,  h, -h,  h,  h,  -h,  h,  h, -h,  h, -h,
                -h, -h, -h, -h,  h, -h,   h, -h, -h,  h,  h, -h,
                 h, -h,  h,  h,  h,  h,  -h, -h,  h, -h,  h,  h
            )
        )
    }

    private fun makeBillboardQuadBuffer(): FloatBuffer = floatBuf(
        floatArrayOf(
            -0.5f, -0.5f, 0f, 0f, 1f,
             0.5f, -0.5f, 0f, 1f, 1f,
             0.5f,  0.5f, 0f, 1f, 0f,
            -0.5f, -0.5f, 0f, 0f, 1f,
             0.5f,  0.5f, 0f, 1f, 0f,
            -0.5f,  0.5f, 0f, 0f, 0f
        )
    )

    companion object {
        private const val WORLD_VERT = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute vec2 aUv;
            attribute float aShade;
            attribute float aEmissive;
            varying vec2 vUv;
            varying float vShade;
            varying float vEmissive;
            varying float vDist;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                vUv = aUv;
                vShade = aShade;
                vEmissive = aEmissive;
                vDist = gl_Position.w;
            }
        """

        private const val WORLD_FRAG = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec3 uFogColor;
            uniform float uFogNear;
            uniform float uFogFar;
            uniform float uLightLevel;
            uniform float uAlpha;
            varying vec2 vUv;
            varying float vShade;
            varying float vEmissive;
            varying float vDist;
            void main() {
                vec4 tex = texture2D(uTex, vUv);
                float lit = mix(vShade * uLightLevel, 1.15, vEmissive);
                vec3 col = tex.rgb * lit;
                float fog = clamp((vDist - uFogNear) / (uFogFar - uFogNear), 0.0, 1.0);
                col = mix(col, uFogColor, fog * (1.0 - vEmissive * 0.65));
                gl_FragColor = vec4(col, tex.a * uAlpha);
            }
        """

        private const val COLOR_VERT = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            varying float vLight;
            varying float vDist;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                vec3 sunDir = normalize(vec3(-0.4, 0.9, 0.35));
                vLight = 0.68 + 0.32 * max(dot(normalize(aNormal), sunDir), 0.0);
                vDist = gl_Position.w;
            }
        """

        private const val COLOR_FRAG = """
            precision mediump float;
            uniform vec4 uColor;
            uniform vec3 uFogColor;
            uniform float uFogNear;
            uniform float uFogFar;
            uniform float uLightLevel;
            uniform float uEmissive;
            varying float vLight;
            varying float vDist;
            void main() {
                float lit = mix(vLight * uLightLevel, 1.1, uEmissive);
                vec3 col = uColor.rgb * lit;
                float fog = clamp((vDist - uFogNear) / (uFogFar - uFogNear), 0.0, 1.0);
                col = mix(col, uFogColor, fog * (1.0 - uEmissive * 0.6));
                gl_FragColor = vec4(col, uColor.a);
            }
        """

        private const val SPRITE_VERT = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                vUv = aUv;
            }
        """

        private const val SPRITE_FRAG = """
            precision mediump float;
            uniform sampler2D uTex;
            varying vec2 vUv;
            void main() {
                gl_FragColor = texture2D(uTex, vUv);
            }
        """
    }
}
