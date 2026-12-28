package com.example.game

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Builds face-culled vertex buffers for the 96x32x96 voxel world.
 * Vertex layout: [x, y, z, u, v, shade, emissive] (7 floats per vertex).
 */
object VoxelMeshBuilder {
    const val FLOATS_PER_VERTEX = 7
    const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4

    class MeshData(
        val opaqueBuffer: FloatBuffer,
        val opaqueVertexCount: Int,
        val translucentBuffer: FloatBuffer,
        val translucentVertexCount: Int
    )

    // Pre-computed directional face shades matching natural sunlight
    private val FACE_SHADE = floatArrayOf(
        0.86f, // +X
        0.80f, // -X
        1.00f, // +Y (top)
        0.58f, // -Y (bottom)
        0.90f, // +Z
        0.74f  // -Z
    )

    private fun isTranslucent(b: Byte): Boolean = b == WorldConst.GLASS || b == WorldConst.WATER

    private class GrowableFloatArray(initialCapacity: Int = 65536) {
        var data = FloatArray(initialCapacity)
        var size = 0

        fun ensure(extra: Int) {
            val needed = size + extra
            if (needed <= data.size) return
            var next = data.size * 2
            while (next < needed) next *= 2
            data = data.copyOf(next)
        }

        fun pushVertex(x: Float, y: Float, z: Float, u: Float, v: Float, shade: Float, emissive: Float) {
            data[size++] = x
            data[size++] = y
            data[size++] = z
            data[size++] = u
            data[size++] = v
            data[size++] = shade
            data[size++] = emissive
        }

        fun toDirectBuffer(): FloatBuffer {
            val bb = ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder())
            val fb = bb.asFloatBuffer()
            fb.put(data, 0, size)
            fb.position(0)
            return fb
        }
    }

    fun build(world: VoxelWorld): MeshData {
        val opaque = GrowableFloatArray(420_000)
        val trans = GrowableFloatArray(60_000)

        val n = world.n
        val h = world.h
        val blocks = world.blocks
        val dirs = WorldConst.DIRS

        // Pre-cache UVs for every (block, face)
        val uvCache = Array(WorldConst.MAX_BLOCK + 1) { b ->
            if (b == 0) emptyArray()
            else Array(6) { f -> TextureAtlas.uvBounds(TextureAtlas.tileForFace(b.toByte(), f)) }
        }

        for (y in 0 until h) {
            val yOff = y * n
            for (z in 0 until n) {
                val zOff = (yOff + z) * n
                for (x in 0 until n) {
                    val b = blocks[zOff + x]
                    if (b == WorldConst.AIR) continue
                    val bInt = b.toInt()
                    val transBlock = isTranslucent(b)
                    val target = if (transBlock) trans else opaque
                    val emissive = if (b == WorldConst.LAMP) 1.0f else 0.0f

                    for (face in 0 until 6) {
                        val d = dirs[face]
                        val nx = x + d[0]
                        val ny = y + d[1]
                        val nz = z + d[2]
                        val visible = if (ny < 0) {
                            true
                        } else if (nx < 0 || nz < 0 || nx >= n || nz >= n || ny >= h) {
                            true
                        } else {
                            val nb = blocks[(ny * n + nz) * n + nx]
                            nb == WorldConst.AIR ||
                                (nb == WorldConst.GLASS && b != WorldConst.GLASS) ||
                                (nb == WorldConst.WATER && b != WorldConst.WATER)
                        }
                        if (!visible) continue

                        val uv = uvCache[bInt][face]
                        val u0 = uv[0]; val v0 = uv[1]
                        val u1 = uv[2]; val v1 = uv[3]
                        val sh = if (b == WorldConst.LAMP) 1.0f else FACE_SHADE[face]

                        val fx = x.toFloat()
                        val fy = y.toFloat()
                        val fz = z.toFloat()

                        target.ensure(6 * FLOATS_PER_VERTEX)
                        when (face) {
                            0 -> { // +X
                                val x1 = fx + 1f; val y1 = fy + 1f; val z1 = fz + 1f
                                target.pushVertex(x1, fy, z1, u0, v1, sh, emissive)
                                target.pushVertex(x1, fy, fz, u1, v1, sh, emissive)
                                target.pushVertex(x1, y1, fz, u1, v0, sh, emissive)
                                target.pushVertex(x1, fy, z1, u0, v1, sh, emissive)
                                target.pushVertex(x1, y1, fz, u1, v0, sh, emissive)
                                target.pushVertex(x1, y1, z1, u0, v0, sh, emissive)
                            }
                            1 -> { // -X
                                val y1 = fy + 1f; val z1 = fz + 1f
                                target.pushVertex(fx, fy, fz, u0, v1, sh, emissive)
                                target.pushVertex(fx, fy, z1, u1, v1, sh, emissive)
                                target.pushVertex(fx, y1, z1, u1, v0, sh, emissive)
                                target.pushVertex(fx, fy, fz, u0, v1, sh, emissive)
                                target.pushVertex(fx, y1, z1, u1, v0, sh, emissive)
                                target.pushVertex(fx, y1, fz, u0, v0, sh, emissive)
                            }
                            2 -> { // +Y
                                val x1 = fx + 1f; val y1 = fy + 1f; val z1 = fz + 1f
                                target.pushVertex(fx, y1, z1, u0, v1, sh, emissive)
                                target.pushVertex(x1, y1, z1, u1, v1, sh, emissive)
                                target.pushVertex(x1, y1, fz, u1, v0, sh, emissive)
                                target.pushVertex(fx, y1, z1, u0, v1, sh, emissive)
                                target.pushVertex(x1, y1, fz, u1, v0, sh, emissive)
                                target.pushVertex(fx, y1, fz, u0, v0, sh, emissive)
                            }
                            3 -> { // -Y
                                val x1 = fx + 1f; val z1 = fz + 1f
                                target.pushVertex(fx, fy, fz, u0, v1, sh, emissive)
                                target.pushVertex(x1, fy, fz, u1, v1, sh, emissive)
                                target.pushVertex(x1, fy, z1, u1, v0, sh, emissive)
                                target.pushVertex(fx, fy, fz, u0, v1, sh, emissive)
                                target.pushVertex(x1, fy, z1, u1, v0, sh, emissive)
                                target.pushVertex(fx, fy, z1, u0, v0, sh, emissive)
                            }
                            4 -> { // +Z
                                val x1 = fx + 1f; val y1 = fy + 1f; val z1 = fz + 1f
                                target.pushVertex(fx, fy, z1, u0, v1, sh, emissive)
                                target.pushVertex(x1, fy, z1, u1, v1, sh, emissive)
                                target.pushVertex(x1, y1, z1, u1, v0, sh, emissive)
                                target.pushVertex(fx, fy, z1, u0, v1, sh, emissive)
                                target.pushVertex(x1, y1, z1, u1, v0, sh, emissive)
                                target.pushVertex(fx, y1, z1, u0, v0, sh, emissive)
                            }
                            5 -> { // -Z
                                val x1 = fx + 1f; val y1 = fy + 1f
                                target.pushVertex(x1, fy, fz, u0, v1, sh, emissive)
                                target.pushVertex(fx, fy, fz, u1, v1, sh, emissive)
                                target.pushVertex(fx, y1, fz, u1, v0, sh, emissive)
                                target.pushVertex(x1, fy, fz, u0, v1, sh, emissive)
                                target.pushVertex(fx, y1, fz, u1, v0, sh, emissive)
                                target.pushVertex(x1, y1, fz, u0, v0, sh, emissive)
                            }
                        }
                    }
                }
            }
        }

        return MeshData(
            opaqueBuffer = opaque.toDirectBuffer(),
            opaqueVertexCount = opaque.size / FLOATS_PER_VERTEX,
            translucentBuffer = trans.toDirectBuffer(),
            translucentVertexCount = trans.size / FLOATS_PER_VERTEX
        )
    }
}
