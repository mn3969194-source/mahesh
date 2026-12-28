package com.example.game

import android.net.Uri
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object WorldConst {
    const val N = 96
    const val H = 32
    const val DEFAULT_SEED = 20261220

    const val AIR: Byte = 0
    const val GRASS: Byte = 1
    const val DIRT: Byte = 2
    const val STONE: Byte = 3
    const val LOG: Byte = 4
    const val LEAVES: Byte = 5
    const val PLANKS: Byte = 6
    const val SAND: Byte = 7
    const val GLASS: Byte = 8
    const val IRON: Byte = 9
    const val GOLD: Byte = 10
    const val COPPER: Byte = 11
    const val DIAMOND: Byte = 12
    const val EMERALD: Byte = 13
    const val COAL: Byte = 14
    const val ROAD: Byte = 15
    const val SIDEWALK: Byte = 16
    const val WALL: Byte = 17
    const val BRICK: Byte = 18
    const val LAMP: Byte = 19
    const val WATER: Byte = 20
    const val MAX_BLOCK = 20

    const val CITY_Y = 8
    const val CITY_MIN = 26
    const val CITY_MAX = 69
    const val CITY_CENTER_X = 48
    const val CITY_CENTER_Z = 48

    const val PW = 0.3f
    const val PH = 1.8f
    const val EYE = 1.62f

    val BLOCK_NAME = mapOf(
        GRASS to "Grass",
        DIRT to "Dirt",
        STONE to "Stone",
        LOG to "Wood",
        LEAVES to "Leaves",
        PLANKS to "Planks",
        SAND to "Sand",
        GLASS to "Glass",
        IRON to "Iron",
        GOLD to "Gold",
        COPPER to "Copper",
        DIAMOND to "Diamond",
        EMERALD to "Emerald",
        COAL to "Coal",
        ROAD to "Road",
        SIDEWALK to "Sidewalk",
        WALL to "Concrete",
        BRICK to "Brick",
        LAMP to "Lamp",
        WATER to "Water"
    )

    val ORE_SET = setOf(IRON, GOLD, COPPER, DIAMOND, EMERALD, COAL)
    val WOOD_SET = setOf(LOG, LEAVES, PLANKS)

    val BLOCK_SLOTS = listOf(
        GRASS, DIRT, STONE, LOG, PLANKS, LEAVES, SAND, GLASS,
        IRON, GOLD, COPPER, DIAMOND, EMERALD, COAL,
        ROAD, SIDEWALK, WALL, BRICK, LAMP
    )

    val DIRS = arrayOf(
        intArrayOf(1, 0, 0),
        intArrayOf(-1, 0, 0),
        intArrayOf(0, 1, 0),
        intArrayOf(0, -1, 0),
        intArrayOf(0, 0, 1),
        intArrayOf(0, 0, -1)
    )
}

data class AxeDef(
    val id: String,
    val name: String,
    val power: Int,
    val colorInt: Int,
    val bladeHex: String,
    val shineHex: String,
    val tag: String
)

val AXE_DEFS = listOf(
    AxeDef("wood_axe", "Wood Axe", 1, 0xFFA67342.toInt(), "#a67342", "#d6a36e", "WOOD"),
    AxeDef("iron_axe", "Iron Axe", 2, 0xFFDDE4EE.toInt(), "#cfd6e0", "#ffffff", "IRON"),
    AxeDef("gold_axe", "Gold Axe", 3, 0xFFFFD84A.toInt(), "#f0b81f", "#fff7a8", "GOLD"),
    AxeDef("diamond_axe", "Diamond Axe", 4, 0xFF38E4FF.toInt(), "#28d6f5", "#d9ffff", "DIA")
)

sealed class HotbarItem(val name: String) {
    data class Axe(val def: AxeDef) : HotbarItem(def.name)
    data class Block(val blockId: Byte) : HotbarItem(WorldConst.BLOCK_NAME[blockId] ?: "Block")
}

val HOTBAR_ITEMS: List<HotbarItem> = buildList {
    AXE_DEFS.forEach { add(HotbarItem.Axe(it)) }
    WorldConst.BLOCK_SLOTS.forEach { add(HotbarItem.Block(it)) }
}

data class PlayerProfile(
    val name: String = "Player",
    val shirt: String = "#3f7fd6",
    val pants: String = "#2b3550",
    val skin: String = "#e0b090",
    val hair: String = "#2b1d14"
)

data class FriendSpec(
    val id: Long,
    val name: String,
    val shirt: String = "#4fa860",
    val pants: String = "#2b3550",
    val skin: String = "#e0b090",
    val hair: String = "#2b1d14"
)

data class PlayerState(
    var x: Float = 48.5f,
    var y: Float = 9f,
    var z: Float = 48.5f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var yaw: Float = 0f,
    var pitch: Float = -0.05f,
    var onGround: Boolean = false,
    var fly: Boolean = false
)

data class RayHit(val x: Int, val y: Int, val z: Int, val px: Int, val py: Int, val pz: Int)

/** Deterministic Mulberry32-compatible PRNG matching the original web world. */
class SeededRng(seed: Int) {
    private var state: Int = seed
    fun nextFloat(): Float {
        state = (state + 0x6D2B79F5)
        var t = (state xor (state ushr 15)) * (1 or state)
        t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
        return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL).toFloat() / 4294967296f
    }
    fun nextInt(bound: Int): Int = floor(nextFloat() * bound).toInt().coerceIn(0, max(0, bound - 1))
}

class VoxelWorld {
    val n = WorldConst.N
    val h = WorldConst.H
    var currentSeed: Int = WorldConst.DEFAULT_SEED
    var blocks = ByteArray(n * n * h)

    fun idx(x: Int, y: Int, z: Int): Int = (y * n + z) * n + x

    fun inBounds(x: Int, y: Int, z: Int): Boolean = x in 0 until n && y in 0 until h && z in 0 until n

    fun get(x: Int, y: Int, z: Int): Byte = if (inBounds(x, y, z)) blocks[idx(x, y, z)] else WorldConst.AIR

    fun set(x: Int, y: Int, z: Int, b: Byte) {
        if (inBounds(x, y, z)) blocks[idx(x, y, z)] = b
    }

    fun isSolid(x: Int, y: Int, z: Int): Boolean {
        if (x < 0 || z < 0 || x >= n || z >= n) return true
        if (y < 0) return false
        return get(x, y, z) != WorldConst.AIR
    }

    fun topY(x: Float, z: Float): Int = topY(floor(x).toInt(), floor(z).toInt())

    fun topY(x: Int, z: Int): Int {
        for (y in h - 1 downTo 0) {
            if (get(x, y, z) != WorldConst.AIR) return y + 1
        }
        return 0
    }

    private fun fillBox(x0: Int, y0: Int, z0: Int, x1: Int, y1: Int, z1: Int, b: Byte) {
        for (y in y0..y1) {
            for (z in z0..z1) {
                for (x in x0..x1) {
                    set(x, y, z, b)
                }
            }
        }
    }

    private fun buildSkyscraper(x0: Int, z0: Int, w: Int, d: Int, floors: Int, wallMat: Byte) {
        val cy = WorldConst.CITY_Y
        val height = floors * 3 + 1
        val x1 = x0 + w - 1
        val z1 = z0 + d - 1
        for (y in cy + 1..cy + height) {
            val isFloor = (y - cy) % 3 == 1
            val isTop = y == cy + height
            for (x in x0..x1) {
                for (z in z0..z1) {
                    val edgeX = x == x0 || x == x1
                    val edgeZ = z == z0 || z == z1
                    if (isTop) {
                        set(x, y, z, if (edgeX || edgeZ) WorldConst.STONE else WorldConst.WALL)
                    } else if (edgeX || edgeZ) {
                        val corner = edgeX && edgeZ
                        if (corner || isFloor) {
                            set(x, y, z, wallMat)
                        } else {
                            val onWin = (edgeX && ((z - z0) % 2 == 1)) || (edgeZ && ((x - x0) % 2 == 1))
                            set(x, y, z, if (onWin) WorldConst.GLASS else wallMat)
                        }
                    } else {
                        set(x, y, z, if (isFloor) WorldConst.PLANKS else WorldConst.AIR)
                    }
                }
            }
        }
        val mx = (x0 + x1) / 2
        set(mx, cy + 1, z0, WorldConst.AIR)
        set(mx, cy + 2, z0, WorldConst.AIR)
        set(mx, cy + 1, z1, WorldConst.AIR)
        set(mx, cy + 2, z1, WorldConst.AIR)
        if (floors >= 5) {
            val mz = (z0 + z1) / 2
            for (k in 1..3) set(mx, cy + height + k, mz, WorldConst.STONE)
            set(mx, cy + height + 4, mz, WorldConst.LAMP)
        }
    }

    private fun buildHouse(x0: Int, z0: Int, w: Int, d: Int, wallMat: Byte) {
        val cy = WorldConst.CITY_Y
        val x1 = x0 + w - 1
        val z1 = z0 + d - 1
        val wh = 4
        for (y in cy + 1..cy + wh) {
            for (x in x0..x1) {
                for (z in z0..z1) {
                    val edge = x == x0 || x == x1 || z == z0 || z == z1
                    if (!edge) {
                        set(x, y, z, WorldConst.AIR)
                        continue
                    }
                    val corner = (x == x0 || x == x1) && (z == z0 || z == z1)
                    if (y == cy + 2 && !corner && ((x - x0) % 2 == 0 || (z - z0) % 2 == 0)) {
                        set(x, y, z, WorldConst.GLASS)
                    } else {
                        set(x, y, z, wallMat)
                    }
                }
            }
        }
        for (step in 0..1) {
            for (x in x0 - 1 + step..x1 + 1 - step) {
                for (z in z0 - 1 + step..z1 + 1 - step) {
                    set(x, cy + wh + 1 + step, z, if (step == 0) WorldConst.PLANKS else WorldConst.LOG)
                }
            }
        }
        val mx = (x0 + x1) / 2
        set(mx, cy + 1, z1, WorldConst.AIR)
        set(mx, cy + 2, z1, WorldConst.AIR)
        set(mx + 1, cy + 3, z1 + 1, WorldConst.LAMP)
    }

    private fun buildCity() {
        val cy = WorldConst.CITY_Y
        val cmin = WorldConst.CITY_MIN
        val cmax = WorldConst.CITY_MAX
        fillBox(cmin, 0, cmin, cmax, cy - 2, cmax, WorldConst.STONE)
        fillBox(cmin, cy - 1, cmin, cmax, cy - 1, cmax, WorldConst.DIRT)
        fillBox(cmin, cy, cmin, cmax, cy, cmax, WorldConst.SIDEWALK)
        fillBox(cmin, cy + 1, cmin, cmax, h - 1, cmax, WorldConst.AIR)

        val roads = intArrayOf(34, 46, 58)
        for (rd in roads) {
            fillBox(cmin, cy, rd, cmax, cy, rd + 3, WorldConst.ROAD)
            fillBox(rd, cy, cmin, rd + 3, cy, cmax, WorldConst.ROAD)
        }
        for (rx in roads) {
            for (rz in roads) {
                for (k in 0..3) {
                    if (k % 2 == 0) {
                        set(rx + k, cy, rz - 1, WorldConst.WALL)
                        set(rx + k, cy, rz + 4, WorldConst.WALL)
                        set(rx - 1, cy, rz + k, WorldConst.WALL)
                        set(rx + 4, cy, rz + k, WorldConst.WALL)
                    }
                }
            }
        }

        // Street lamps along avenues
        for (rd in roads) {
            var p = cmin + 2
            while (p <= cmax - 2) {
                val spots = arrayOf(
                    intArrayOf(p, rd - 1),
                    intArrayOf(p, rd + 4),
                    intArrayOf(rd - 1, p),
                    intArrayOf(rd + 4, p)
                )
                for (s in spots) {
                    val lx = s[0]
                    val lz = s[1]
                    if (get(lx, cy, lz) == WorldConst.SIDEWALK) {
                        set(lx, cy + 1, lz, WorldConst.STONE)
                        set(lx, cy + 2, lz, WorldConst.STONE)
                        set(lx, cy + 3, lz, WorldConst.STONE)
                        set(lx, cy + 4, lz, WorldConst.LAMP)
                    }
                }
                p += 6
            }
        }

        // Central Park with fountain & trees
        fillBox(38, cy, 38, 45, cy, 45, WorldConst.GRASS)
        fillBox(40, cy, 40, 43, cy, 43, WorldConst.WATER)
        set(41, cy + 1, 41, WorldConst.STONE)
        set(42, cy + 1, 41, WorldConst.STONE)
        set(41, cy + 1, 42, WorldConst.STONE)
        set(42, cy + 1, 42, WorldConst.STONE)
        set(41, cy + 2, 41, WorldConst.LAMP)
        set(42, cy + 2, 42, WorldConst.WATER)

        val parkTrees = arrayOf(intArrayOf(39, 39), intArrayOf(44, 39), intArrayOf(39, 44), intArrayOf(44, 44))
        for (pt in parkTrees) {
            val tx = pt[0]
            val tz = pt[1]
            for (k in 1..4) set(tx, cy + k, tz, WorldConst.LOG)
            for (dx in -1..1) {
                for (dz in -1..1) {
                    set(tx + dx, cy + 4, tz + dz, WorldConst.LEAVES)
                    if (abs(dx) + abs(dz) <= 1) set(tx + dx, cy + 5, tz + dz, WorldConst.LEAVES)
                }
            }
        }

        // 10 Downtown Skyscrapers & Towers
        buildSkyscraper(27, 27, 6, 6, 6, WorldConst.WALL)
        buildSkyscraper(39, 27, 6, 6, 5, WorldConst.BRICK)
        buildSkyscraper(51, 27, 6, 6, 7, WorldConst.WALL)
        buildSkyscraper(63, 27, 6, 6, 4, WorldConst.STONE)
        buildSkyscraper(27, 39, 6, 6, 5, WorldConst.BRICK)
        buildSkyscraper(51, 39, 6, 6, 6, WorldConst.WALL)
        buildSkyscraper(63, 39, 6, 6, 5, WorldConst.BRICK)
        buildSkyscraper(27, 51, 6, 6, 4, WorldConst.STONE)
        buildSkyscraper(39, 51, 6, 6, 5, WorldConst.WALL)
        buildSkyscraper(63, 51, 6, 6, 4, WorldConst.WALL)

        // 5 Residential Houses
        buildHouse(28, 63, 5, 5, WorldConst.BRICK)
        buildHouse(39, 63, 5, 5, WorldConst.PLANKS)
        buildHouse(51, 63, 5, 5, WorldConst.BRICK)
        buildHouse(63, 63, 5, 5, WorldConst.PLANKS)
        buildHouse(51, 51, 5, 5, WorldConst.WALL)

        // Spawn plaza sidewalk
        fillBox(46, cy, 46, 49, cy, 49, WorldConst.SIDEWALK)
    }

    fun generate(seed: Int) {
        currentSeed = seed
        blocks = ByteArray(n * n * h)
        val r = SeededRng(seed)
        val a = r.nextFloat() * 6.28f
        val b = r.nextFloat() * 6.28f
        val c = r.nextFloat() * 6.28f

        for (x in 0 until n) {
            for (z in 0 until n) {
                var height = (9.0 +
                    3.0 * sin(x * 0.09 + a) +
                    3.0 * cos(z * 0.08 + b) +
                    2.0 * sin((x + z) * 0.05 + c) +
                    1.1 * sin(x * 0.22 + z * 0.18 + a)).roundToInt()
                height = height.coerceIn(4, 18)
                for (y in 0..height) {
                    val t = when {
                        y == height -> if (height <= 6) WorldConst.SAND else WorldConst.GRASS
                        y >= height - 3 -> if (height <= 6) WorldConst.SAND else WorldConst.DIRT
                        else -> WorldConst.STONE
                    }
                    set(x, y, z, t)
                }
            }
        }

        buildCity()

        fun placeVein(block: Byte, count: Int, maxY: Int, size: Int) {
            repeat(count) {
                var x = 1 + r.nextInt(n - 2)
                var y = r.nextInt(maxY)
                var z = 1 + r.nextInt(n - 2)
                repeat(size) {
                    if (inBounds(x, y, z) && get(x, y, z) == WorldConst.STONE) {
                        set(x, y, z, block)
                    }
                    when (r.nextInt(6)) {
                        0 -> x++
                        1 -> x--
                        2 -> y++
                        3 -> y--
                        4 -> z++
                        else -> z--
                    }
                }
            }
        }

        placeVein(WorldConst.COAL, 120, 10, 6)
        placeVein(WorldConst.COPPER, 95, 9, 5)
        placeVein(WorldConst.IRON, 90, 8, 5)
        placeVein(WorldConst.GOLD, 68, 7, 4)
        placeVein(WorldConst.EMERALD, 52, 6, 3)
        placeVein(WorldConst.DIAMOND, 60, 6, 3)

        val trees = (n * n) / 95
        val cmin = WorldConst.CITY_MIN
        val cmax = WorldConst.CITY_MAX
        repeat(trees) {
            val x = 2 + r.nextInt(n - 4)
            val z = 2 + r.nextInt(n - 4)
            if (x in (cmin - 2)..(cmax + 2) && z in (cmin - 2)..(cmax + 2)) return@repeat
            val y = topY(x, z)
            if (get(x, y - 1, z) != WorldConst.GRASS) return@repeat
            val th = 4 + r.nextInt(2)
            for (k in 0 until th) set(x, y + k, z, WorldConst.LOG)
            for (dy in th - 2..th + 1) {
                val rad = if (dy >= th) 1 else 2
                for (dx in -rad..rad) {
                    for (dz in -rad..rad) {
                        if (abs(dx) == rad && abs(dz) == rad && r.nextFloat() < 0.5f) continue
                        if (get(x + dx, y + dy, z + dz) == WorldConst.AIR) {
                            set(x + dx, y + dy, z + dz, WorldConst.LEAVES)
                        }
                    }
                }
            }
        }
    }

    fun findSpawn(): FloatArray = floatArrayOf(
        WorldConst.CITY_CENTER_X + 0.5f,
        (WorldConst.CITY_Y + 1).toFloat(),
        WorldConst.CITY_CENTER_Z + 0.5f
    )

    fun boxHit(px: Float, py: Float, pz: Float): Boolean {
        val pw = WorldConst.PW
        val ph = WorldConst.PH
        val x0 = floor(px - pw).toInt()
        val x1 = floor(px + pw).toInt()
        val y0 = floor(py).toInt()
        val y1 = floor(py + ph - 0.001f).toInt()
        val z0 = floor(pz - pw).toInt()
        val z1 = floor(pz + pw).toInt()
        for (x in x0..x1) {
            for (y in y0..y1) {
                for (z in z0..z1) {
                    if (isSolid(x, y, z)) return true
                }
            }
        }
        return false
    }

    fun stepPlayer(
        p: PlayerState,
        dt: Float,
        wishX: Float,
        wishZ: Float,
        jump: Boolean,
        up: Boolean,
        down: Boolean,
        onRespawn: () -> Unit
    ) {
        val speed = if (p.fly) 11f else 5.2f
        p.vx = wishX * speed
        p.vz = wishZ * speed
        if (p.fly) {
            p.vy = (if (up) 8f else 0f) - (if (down) 8f else 0f)
        } else {
            p.vy -= 28f * dt
            if (p.vy < -40f) p.vy = -40f
            if (jump && p.onGround) {
                p.vy = 8.9f
                p.onGround = false
            }
        }
        val nx = p.x + p.vx * dt
        if (!boxHit(nx, p.y, p.z)) p.x = nx
        val nz = p.z + p.vz * dt
        if (!boxHit(p.x, p.y, nz)) p.z = nz
        val ny = p.y + p.vy * dt
        if (!boxHit(p.x, ny, p.z)) {
            p.y = ny
            p.onGround = false
        } else {
            if (p.vy < 0f) {
                val sy = floor(ny).toInt() + 1f
                if (!boxHit(p.x, sy, p.z)) p.y = sy
                p.onGround = true
            }
            p.vy = 0f
        }
        if (p.y < -10f) {
            val s = findSpawn()
            p.x = s[0]
            p.y = s[1]
            p.z = s[2]
            p.vy = 0f
            onRespawn()
        }
    }

    fun raycast(
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float,
        maxD: Float
    ): RayHit? {
        var x = floor(ox).toInt()
        var y = floor(oy).toInt()
        var z = floor(oz).toInt()
        val sx = if (dx > 0f) 1 else -1
        val sy = if (dy > 0f) 1 else -1
        val sz = if (dz > 0f) 1 else -1
        val tdx = if (dx != 0f) abs(1f / dx) else Float.POSITIVE_INFINITY
        val tdy = if (dy != 0f) abs(1f / dy) else Float.POSITIVE_INFINITY
        val tdz = if (dz != 0f) abs(1f / dz) else Float.POSITIVE_INFINITY
        var tx = when {
            dx > 0f -> (x + 1f - ox) * tdx
            dx < 0f -> (ox - x) * tdx
            else -> Float.POSITIVE_INFINITY
        }
        var ty = when {
            dy > 0f -> (y + 1f - oy) * tdy
            dy < 0f -> (oy - y) * tdy
            else -> Float.POSITIVE_INFINITY
        }
        var tz = when {
            dz > 0f -> (z + 1f - oz) * tdz
            dz < 0f -> (oz - z) * tdz
            else -> Float.POSITIVE_INFINITY
        }
        var px = x
        var py = y
        var pz = z
        var t = 0f
        while (t <= maxD) {
            if (inBounds(x, y, z) && blocks[idx(x, y, z)] != WorldConst.AIR) {
                return RayHit(x, y, z, px, py, pz)
            }
            px = x
            py = y
            pz = z
            if (tx < ty && tx < tz) {
                t = tx; x += sx; tx += tdx
            } else if (ty < tz) {
                t = ty; y += sy; ty += tdy
            } else {
                t = tz; z += sz; tz += tdz
            }
        }
        return null
    }

    fun overlapsPlayer(bx: Int, by: Int, bz: Int, p: PlayerState): Boolean {
        val pw = WorldConst.PW
        val ph = WorldConst.PH
        return bx < p.x + pw && bx + 1 > p.x - pw &&
            by < p.y + ph && by + 1 > p.y &&
            bz < p.z + pw && bz + 1 > p.z - pw
    }
}

object InviteLinkHelper {
    fun buildInviteUrl(seed: Int, profile: PlayerProfile): String {
        val cleanName = Uri.encode(profile.name.ifBlank { "Player" }.take(16))
        val shirt = profile.shirt.removePrefix("#")
        val pants = profile.pants.removePrefix("#")
        val skin = profile.skin.removePrefix("#")
        val hair = profile.hair.removePrefix("#")
        return "maheshworld://join?seed=$seed&host=$cleanName&shirt=$shirt&pants=$pants&skin=$skin&hair=$hair"
    }

    data class InvitePayload(val seed: Int, val host: FriendSpec?)

    fun parseInviteUri(uri: Uri?): InvitePayload? {
        if (uri == null) return null
        val seedParam = uri.getQueryParameter("seed")?.toIntOrNull() ?: return null
        val hostName = uri.getQueryParameter("host")?.take(16)
        val host = if (!hostName.isNullOrBlank()) {
            fun safeHex(v: String?, fallback: String): String {
                val c = v?.trim()?.removePrefix("#") ?: return fallback
                return if (Regex("^[0-9a-fA-F]{6}$").matches(c)) "#$c" else fallback
            }
            FriendSpec(
                id = System.nanoTime(),
                name = hostName,
                shirt = safeHex(uri.getQueryParameter("shirt"), "#3f7fd6"),
                pants = safeHex(uri.getQueryParameter("pants"), "#2b3550"),
                skin = safeHex(uri.getQueryParameter("skin"), "#e0b090"),
                hair = safeHex(uri.getQueryParameter("hair"), "#2b1d14")
            )
        } else null
        return InvitePayload(seed = seedParam, host = host)
    }
}

fun parseColorHex(hex: String, fallback: Int = 0xFF3F7FD6.toInt()): Int = try {
    android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex")
} catch (_: IllegalArgumentException) {
    fallback
}

fun hypot2(a: Float, b: Float): Float = hypot(a.toDouble(), b.toDouble()).toFloat()
fun degToRad(d: Float): Float = (d * PI / 180.0).toFloat()
