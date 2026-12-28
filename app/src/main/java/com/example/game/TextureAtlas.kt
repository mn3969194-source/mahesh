package com.example.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Generates crisp 16x16 procedural pixel-art textures matching the original
 * Mahesh block world palette, packed into a 16x4 OpenGL texture atlas plus
 * individual Bitmap icons for the Jetpack Compose hotbar & splash screen.
 */
object TextureAtlas {
    const val TILE_PX = 16
    const val COLS = 8
    const val ROWS = 4

    // Atlas tile indices
    const val T_GRASS_TOP = 0
    const val T_DIRT = 1
    const val T_GRASS_SIDE = 2
    const val T_STONE = 3
    const val T_LOG_SIDE = 4
    const val T_LOG_TOP = 5
    const val T_LEAVES = 6
    const val T_PLANKS = 7
    const val T_SAND = 8
    const val T_GLASS = 9
    const val T_IRON = 10
    const val T_GOLD = 11
    const val T_COPPER = 12
    const val T_DIAMOND = 13
    const val T_EMERALD = 14
    const val T_COAL = 15
    const val T_ROAD = 16
    const val T_SIDEWALK = 17
    const val T_WALL = 18
    const val T_BRICK = 19
    const val T_LAMP = 20
    const val T_WATER = 21

    private fun shade(hex: Int, k: Float): Int {
        fun ch(v: Int): Int = min(255, max(0, (v + k * 255f).roundToInt()))
        return Color.rgb(ch((hex shr 16) and 0xFF), ch((hex shr 8) and 0xFF), ch(hex and 0xFF))
    }

    private fun mkTile(draw: (Canvas, Paint) -> Unit): Bitmap {
        val bmp = Bitmap.createBitmap(TILE_PX, TILE_PX, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
        draw(c, p)
        return bmp
    }

    private fun speckle(c: Canvas, p: Paint, base: Int, variance: Float, seed: Int) {
        val r = SeededRng(seed)
        for (y in 0 until TILE_PX) {
            for (x in 0 until TILE_PX) {
                p.color = shade(base, (r.nextFloat() - 0.5f) * variance)
                c.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, p)
            }
        }
    }

    private fun rect(c: Canvas, p: Paint, x: Int, y: Int, w: Int, h: Int, col: Int) {
        p.color = col
        c.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), p)
    }

    private data class Speck(val x: Int, val y: Int, val w: Int, val h: Int, val col: String)

    private fun oreTile(seed: Int, specks: List<Speck>): Bitmap = mkTile { c, p ->
        speckle(c, p, 0x848484, 0.18f, seed)
        val r = SeededRng(seed + 100)
        val crack = Color.argb(115, 55, 55, 55)
        repeat(10) {
            rect(c, p, r.nextInt(15), r.nextInt(15), 2, 1, crack)
        }
        specks.forEach { s ->
            rect(c, p, s.x, s.y, s.w, s.h, Color.parseColor(s.col))
        }
    }

    fun generateAxeIcon(bladeHex: String, shineHex: String): Bitmap = mkTile { c, p ->
        c.drawColor(Color.TRANSPARENT)
        for (i in 0..10) {
            val col = if (i % 2 == 0) Color.parseColor("#8c5a32") else Color.parseColor("#6e4320")
            rect(c, p, 2 + i, 13 - i, 2, 2, col)
        }
        val blade = Color.parseColor(bladeHex)
        rect(c, p, 7, 2, 5, 2, blade)
        rect(c, p, 6, 3, 7, 3, blade)
        rect(c, p, 7, 6, 6, 2, blade)
        rect(c, p, 9, 8, 3, 2, blade)
        val shine = Color.parseColor(shineHex)
        rect(c, p, 7, 2, 4, 1, shine)
        rect(c, p, 11, 3, 2, 4, shine)
        rect(c, p, 10, 7, 2, 2, shine)
    }

    class AtlasBundle(
        val atlasBitmap: Bitmap,
        val blockIcons: Map<Byte, Bitmap>,
        val axeIcons: Map<String, Bitmap>,
        val tileBitmaps: Map<Int, Bitmap>
    )

    fun build(): AtlasBundle {
        val tiles = mutableMapOf<Int, Bitmap>()
        tiles[T_GRASS_TOP] = mkTile { c, p -> speckle(c, p, 0x5FA844, 0.28f, 1) }
        tiles[T_DIRT] = mkTile { c, p -> speckle(c, p, 0x8A5A35, 0.25f, 2) }
        tiles[T_GRASS_SIDE] = mkTile { c, p ->
            speckle(c, p, 0x8A5A35, 0.25f, 3)
            val r = SeededRng(4)
            for (x in 0 until TILE_PX) {
                val d = 3 + r.nextInt(3)
                for (y in 0 until d) {
                    p.color = shade(0x5FA844, (r.nextFloat() - 0.5f) * 0.28f)
                    c.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, p)
                }
            }
        }
        tiles[T_STONE] = mkTile { c, p ->
            speckle(c, p, 0x8C8C8C, 0.18f, 5)
            val r = SeededRng(6)
            val dark = Color.argb(115, 60, 60, 60)
            repeat(14) { rect(c, p, r.nextInt(16), r.nextInt(16), 2, 1, dark) }
        }
        tiles[T_LOG_SIDE] = mkTile { c, p ->
            for (x in 0 until TILE_PX) {
                val k = (if (x % 4 == 0) -0.12f else 0f) + ((x * 7) % 5) * 0.015f
                for (y in 0 until TILE_PX) {
                    p.color = shade(0x6B4A2B, k + (sin(y * 1.7 + x) * 0.02).toFloat())
                    c.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, p)
                }
            }
        }
        tiles[T_LOG_TOP] = mkTile { c, p ->
            for (y in 0 until TILE_PX) {
                for (x in 0 until TILE_PX) {
                    val d = max(abs(x - 7.5f), abs(y - 7.5f))
                    p.color = if (d > 6.5f) shade(0x5A3D22, 0f)
                    else shade(0xB08D57, if (d.toInt() % 2 == 0) 0f else -0.1f)
                    c.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, p)
                }
            }
        }
        tiles[T_LEAVES] = mkTile { c, p ->
            speckle(c, p, 0x3F8F33, 0.4f, 7)
            val r = SeededRng(8)
            val dark = Color.argb(128, 20, 60, 20)
            repeat(18) { rect(c, p, r.nextInt(16), r.nextInt(16), 1, 1, dark) }
        }
        tiles[T_PLANKS] = mkTile { c, p ->
            speckle(c, p, 0xB88B4F, 0.1f, 9)
            val seam = Color.argb(140, 70, 45, 20)
            val vSeam = Color.argb(102, 70, 45, 20)
            for (y in 3 until TILE_PX step 4) rect(c, p, 0, y, 16, 1, seam)
            for (y in 0 until TILE_PX step 4) rect(c, p, (y * 5) % 16, y, 1, 3, vSeam)
        }
        tiles[T_SAND] = mkTile { c, p -> speckle(c, p, 0xDCD199, 0.12f, 10) }
        tiles[T_GLASS] = mkTile { c, p ->
            rect(c, p, 0, 0, 16, 16, Color.argb(95, 160, 220, 255))
            val rim = Color.argb(235, 255, 255, 255)
            rect(c, p, 0, 0, 16, 1, rim)
            rect(c, p, 0, 0, 1, 16, rim)
            rect(c, p, 15, 0, 1, 16, rim)
            rect(c, p, 0, 15, 16, 1, rim)
            val glint = Color.argb(180, 255, 255, 255)
            rect(c, p, 3, 3, 2, 1, glint)
            rect(c, p, 4, 4, 2, 1, glint)
        }
        tiles[T_IRON] = oreTile(11, listOf(
            Speck(2, 3, 3, 2, "#dfe5ee"), Speck(3, 3, 1, 1, "#ffffff"),
            Speck(8, 2, 3, 2, "#c7cdd8"), Speck(10, 7, 3, 3, "#dfe5ee"),
            Speck(11, 8, 1, 1, "#9ea6b5"), Speck(3, 10, 4, 2, "#cfd6e0"),
            Speck(5, 10, 1, 1, "#ffffff"), Speck(11, 12, 2, 2, "#c4cbd6")
        ))
        tiles[T_GOLD] = oreTile(13, listOf(
            Speck(2, 2, 3, 2, "#ffe34d"), Speck(3, 2, 1, 1, "#fff9bd"),
            Speck(9, 3, 3, 2, "#f0b81f"), Speck(5, 7, 3, 3, "#ffdb3b"),
            Speck(6, 8, 1, 1, "#fff6a6"), Speck(11, 9, 3, 2, "#e3a714"),
            Speck(2, 11, 3, 2, "#ffe34d"), Speck(8, 12, 3, 2, "#c98c0a")
        ))
        tiles[T_COPPER] = oreTile(15, listOf(
            Speck(2, 3, 3, 2, "#d97845"), Speck(3, 3, 1, 1, "#ffbd94"),
            Speck(9, 2, 3, 2, "#c46233"), Speck(6, 7, 3, 2, "#e68a55"),
            Speck(10, 8, 2, 2, "#559985"), Speck(2, 10, 3, 2, "#cf6c38"),
            Speck(9, 12, 3, 2, "#e8905d"), Speck(12, 5, 2, 2, "#5ea690")
        ))
        tiles[T_DIAMOND] = oreTile(17, listOf(
            Speck(3, 2, 3, 3, "#3de8ff"), Speck(4, 2, 1, 1, "#d9ffff"),
            Speck(10, 4, 3, 2, "#17c2e8"), Speck(10, 4, 1, 1, "#c7fbff"),
            Speck(4, 9, 3, 3, "#3de8ff"), Speck(5, 10, 1, 1, "#0d8fb3"),
            Speck(10, 11, 3, 2, "#4ff0ff"), Speck(11, 11, 1, 1, "#ffffff")
        ))
        tiles[T_EMERALD] = oreTile(19, listOf(
            Speck(3, 3, 3, 3, "#2be06f"), Speck(4, 3, 1, 1, "#c2ffd9"),
            Speck(10, 2, 2, 3, "#14b853"), Speck(8, 8, 3, 3, "#2be06f"),
            Speck(9, 8, 1, 1, "#b5ffcf"), Speck(2, 10, 3, 3, "#129c46"),
            Speck(3, 11, 1, 1, "#7affaa"), Speck(11, 12, 2, 2, "#2be06f")
        ))
        tiles[T_COAL] = oreTile(21, listOf(
            Speck(2, 2, 3, 3, "#1e1e24"), Speck(3, 2, 1, 1, "#3c3c45"),
            Speck(9, 3, 3, 2, "#18181c"), Speck(5, 7, 4, 3, "#1b1b21"),
            Speck(6, 8, 1, 1, "#34343d"), Speck(11, 8, 3, 3, "#16161a"),
            Speck(2, 11, 3, 2, "#222229"), Speck(9, 12, 3, 2, "#1c1c21")
        ))
        tiles[T_ROAD] = mkTile { c, p ->
            speckle(c, p, 0x2E3138, 0.12f, 31)
            rect(c, p, 0, 7, 16, 2, Color.parseColor("#505560"))
        }
        tiles[T_SIDEWALK] = mkTile { c, p ->
            speckle(c, p, 0xB8BCC4, 0.1f, 32)
            val line = Color.argb(115, 80, 84, 92)
            rect(c, p, 0, 0, 16, 1, line)
            rect(c, p, 0, 0, 1, 16, line)
            rect(c, p, 0, 8, 16, 1, line)
            rect(c, p, 8, 0, 1, 16, line)
        }
        tiles[T_WALL] = mkTile { c, p ->
            speckle(c, p, 0xD4D9E2, 0.08f, 33)
            val line = Color.argb(64, 120, 126, 138)
            rect(c, p, 0, 7, 16, 1, line)
            rect(c, p, 0, 15, 16, 1, line)
        }
        tiles[T_BRICK] = mkTile { c, p ->
            speckle(c, p, 0xB05442, 0.16f, 34)
            val mortar = Color.parseColor("#cfc4b8")
            for (y in 0 until TILE_PX step 4) rect(c, p, 0, y, 16, 1, mortar)
            for (y in 0 until TILE_PX step 8) {
                rect(c, p, 7, y, 1, 4, mortar)
                rect(c, p, 15, y + 4, 1, 4, mortar)
            }
        }
        tiles[T_LAMP] = mkTile { c, p ->
            speckle(c, p, 0xFFE46B, 0.1f, 35)
            rect(c, p, 3, 3, 10, 10, Color.parseColor("#fffbe0"))
        }
        tiles[T_WATER] = mkTile { c, p ->
            speckle(c, p, 0x2A88E6, 0.2f, 36)
            val rip = Color.argb(120, 190, 235, 255)
            rect(c, p, 2, 4, 6, 1, rip)
            rect(c, p, 8, 11, 5, 1, rip)
        }

        // Pack into 128x64 atlas (8 cols x 4 rows of 16x16 tiles)
        val atlas = Bitmap.createBitmap(COLS * TILE_PX, ROWS * TILE_PX, Bitmap.Config.ARGB_8888)
        val ac = Canvas(atlas)
        val ap = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
        tiles.forEach { (idx, bmp) ->
            val col = idx % COLS
            val row = idx / COLS
            ac.drawBitmap(bmp, (col * TILE_PX).toFloat(), (row * TILE_PX).toFloat(), ap)
        }

        // Scale up crisp nearest-neighbor icons for UI hotbar
        fun iconFor(tileIdx: Int): Bitmap = Bitmap.createScaledBitmap(tiles[tileIdx]!!, 64, 64, false)

        val blockIcons = mapOf(
            WorldConst.GRASS to iconFor(T_GRASS_TOP),
            WorldConst.DIRT to iconFor(T_DIRT),
            WorldConst.STONE to iconFor(T_STONE),
            WorldConst.LOG to iconFor(T_LOG_SIDE),
            WorldConst.PLANKS to iconFor(T_PLANKS),
            WorldConst.LEAVES to iconFor(T_LEAVES),
            WorldConst.SAND to iconFor(T_SAND),
            WorldConst.GLASS to iconFor(T_GLASS),
            WorldConst.IRON to iconFor(T_IRON),
            WorldConst.GOLD to iconFor(T_GOLD),
            WorldConst.COPPER to iconFor(T_COPPER),
            WorldConst.DIAMOND to iconFor(T_DIAMOND),
            WorldConst.EMERALD to iconFor(T_EMERALD),
            WorldConst.COAL to iconFor(T_COAL),
            WorldConst.ROAD to iconFor(T_ROAD),
            WorldConst.SIDEWALK to iconFor(T_SIDEWALK),
            WorldConst.WALL to iconFor(T_WALL),
            WorldConst.BRICK to iconFor(T_BRICK),
            WorldConst.LAMP to iconFor(T_LAMP),
            WorldConst.WATER to iconFor(T_WATER)
        )

        val axeIcons = AXE_DEFS.associate { def ->
            def.id to Bitmap.createScaledBitmap(generateAxeIcon(def.bladeHex, def.shineHex), 64, 64, false)
        }

        return AtlasBundle(atlas, blockIcons, axeIcons, tiles)
    }

    /** Returns tile index for a block and face (0=+X, 1=-X, 2=+Y, 3=-Y, 4=+Z, 5=-Z). */
    fun tileForFace(block: Byte, face: Int): Int = when (block) {
        WorldConst.GRASS -> when (face) {
            2 -> T_GRASS_TOP
            3 -> T_DIRT
            else -> T_GRASS_SIDE
        }
        WorldConst.DIRT -> T_DIRT
        WorldConst.STONE -> T_STONE
        WorldConst.LOG -> if (face == 2 || face == 3) T_LOG_TOP else T_LOG_SIDE
        WorldConst.LEAVES -> T_LEAVES
        WorldConst.PLANKS -> T_PLANKS
        WorldConst.SAND -> T_SAND
        WorldConst.GLASS -> T_GLASS
        WorldConst.IRON -> T_IRON
        WorldConst.GOLD -> T_GOLD
        WorldConst.COPPER -> T_COPPER
        WorldConst.DIAMOND -> T_DIAMOND
        WorldConst.EMERALD -> T_EMERALD
        WorldConst.COAL -> T_COAL
        WorldConst.ROAD -> T_ROAD
        WorldConst.SIDEWALK -> T_SIDEWALK
        WorldConst.WALL -> T_WALL
        WorldConst.BRICK -> T_BRICK
        WorldConst.LAMP -> T_LAMP
        WorldConst.WATER -> T_WATER
        else -> T_STONE
    }

    /** UV bounds [u0, v0, u1, v1] with half-pixel inset to prevent atlas seam bleeding. */
    fun uvBounds(tileIdx: Int): FloatArray {
        val w = (COLS * TILE_PX).toFloat()
        val h = (ROWS * TILE_PX).toFloat()
        val col = tileIdx % COLS
        val row = tileIdx / COLS
        val pad = 0.08f
        val u0 = (col * TILE_PX + pad) / w
        val v0 = (row * TILE_PX + pad) / h
        val u1 = ((col + 1) * TILE_PX - pad) / w
        val v1 = ((row + 1) * TILE_PX - pad) / h
        return floatArrayOf(u0, v0, u1, v1)
    }

    fun particleColorFor(block: Byte): Int = when (block) {
        WorldConst.GRASS -> 0xFF5FA844.toInt()
        WorldConst.DIRT -> 0xFF8A5A35.toInt()
        WorldConst.STONE -> 0xFF8C8C8C.toInt()
        WorldConst.LOG -> 0xFF6B4A2B.toInt()
        WorldConst.LEAVES -> 0xFF3F8F33.toInt()
        WorldConst.PLANKS -> 0xFFB88B4F.toInt()
        WorldConst.SAND -> 0xFFDCD199.toInt()
        WorldConst.GLASS -> 0xFFA0DCFF.toInt()
        WorldConst.IRON -> 0xFFDFE5EE.toInt()
        WorldConst.GOLD -> 0xFFFFE34D.toInt()
        WorldConst.COPPER -> 0xFFD97845.toInt()
        WorldConst.DIAMOND -> 0xFF3DE8FF.toInt()
        WorldConst.EMERALD -> 0xFF2BE06F.toInt()
        WorldConst.COAL -> 0xFF2E2E35.toInt()
        WorldConst.ROAD -> 0xFF383C44.toInt()
        WorldConst.SIDEWALK -> 0xFFB8BCC4.toInt()
        WorldConst.WALL -> 0xFFD4D9E2.toInt()
        WorldConst.BRICK -> 0xFFB05442.toInt()
        WorldConst.LAMP -> 0xFFFFE46B.toInt()
        WorldConst.WATER -> 0xFF2A88E6.toInt()
        else -> 0xFFD8D8D8.toInt()
    }
}
