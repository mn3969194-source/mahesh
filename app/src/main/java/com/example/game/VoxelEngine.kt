package com.example.game

import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class ActorEntity(
    val id: Long,
    val name: String,
    val skin: Int,
    val shirt: Int,
    val hair: Int,
    val pants: Int,
    val accentHex: String,
    var x: Float,
    var y: Float,
    var z: Float,
    var dir: Float = Random.nextFloat() * 6.28f,
    var timer: Float = 0f,
    var animTime: Float = Random.nextFloat() * 10f,
    var walking: Boolean = false
)

class CrystalEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    val colorInt: Int,
    val phase: Float
)

class ParticleEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var rotX: Float,
    var rotY: Float,
    val colorInt: Int,
    var life: Float
)

interface EngineListener {
    fun onToast(message: String)
    fun onCrystalsChanged(found: Int, total: Int, popped: Boolean)
    fun onFlyChanged(flying: Boolean)
    fun onNightChanged(night: Boolean)
    fun onFriendsChanged(friends: List<FriendSpec>)
}

/**
 * Thread-safe voxel simulation engine stepped from the OpenGL render thread.
 */
class VoxelEngine(private val listener: EngineListener) {
    val world = VoxelWorld()
    val player = PlayerState()

    val npcs = mutableListOf<ActorEntity>()
    val friends = mutableListOf<ActorEntity>()
    val friendSpecs = mutableListOf<FriendSpec>()
    val crystals = mutableListOf<CrystalEntity>()
    val particles = mutableListOf<ParticleEntity>()

    @Volatile
    var activeInput: Boolean = false

    @Volatile
    var moveStickX: Float = 0f

    @Volatile
    var moveStickY: Float = 0f

    @Volatile
    var jumpHeld: Boolean = false

    @Volatile
    var selectedSlot: Int = 4 // Grass default

    @Volatile
    var nightMode: Boolean = false

    @Volatile
    var targetHit: RayHit? = null

    @Volatile
    var swingT: Float = 0f

    @Volatile
    var meshVersion: Int = 0

    @Volatile
    var pendingMesh: VoxelMeshBuilder.MeshData? = null

    private var crystalsFound = 0
    private var worldTime = 0f
    private var meshDirty = false
    private val actions = ConcurrentLinkedQueue<() -> Unit>()

    init {
        initNewWorld(WorldConst.DEFAULT_SEED)
    }

    fun enqueue(action: () -> Unit) {
        actions.add(action)
    }

    fun addLookDelta(dx: Float, dy: Float) {
        player.yaw -= dx * 0.0055f
        player.pitch = (player.pitch - dy * 0.0055f).coerceIn(-1.52f, 1.52f)
    }

    fun requestNewWorld(seed: Int) = enqueue {
        initNewWorld(seed)
        listener.onToast("New Big City world created!")
    }

    fun requestTeleportCity() = enqueue {
        val s = world.findSpawn()
        player.x = s[0]; player.y = s[1]; player.z = s[2]; player.vy = 0f
        listener.onToast("Teleported to Big City plaza!")
    }

    fun requestToggleFly() = enqueue {
        player.fly = !player.fly
        player.vy = 0f
        listener.onFlyChanged(player.fly)
        listener.onToast(if (player.fly) "Flying on" else "Flying off")
    }

    fun requestToggleNight() = enqueue {
        nightMode = !nightMode
        listener.onNightChanged(nightMode)
    }

    fun requestBreak() = enqueue {
        doBreak()
    }

    fun requestPlace() = enqueue {
        doPlace()
    }

    fun requestSpawnFriend(spec: FriendSpec) = enqueue {
        spawnFriendInternal(spec)
    }

    fun requestLoadSnapshot(
        blocks: ByteArray,
        seed: Int,
        px: Float,
        py: Float,
        pz: Float,
        yaw: Float,
        pitch: Float
    ) = enqueue {
        if (blocks.size == world.blocks.size) {
            System.arraycopy(blocks, 0, world.blocks, 0, blocks.size)
            world.currentSeed = seed
            player.x = px; player.y = py; player.z = pz
            player.yaw = yaw; player.pitch = pitch; player.vy = 0f
            meshDirty = true
            spawnNPCs(seed)
            spawnCrystals(seed)
            listener.onToast("World loaded")
        }
    }

    data class WorldSnapshot(
        val blocks: ByteArray,
        val seed: Int,
        val px: Float,
        val py: Float,
        val pz: Float,
        val yaw: Float,
        val pitch: Float
    )

    fun captureSnapshot(): WorldSnapshot = WorldSnapshot(
        blocks = world.blocks.copyOf(),
        seed = world.currentSeed,
        px = player.x,
        py = player.y,
        pz = player.z,
        yaw = player.yaw,
        pitch = player.pitch
    )

    private fun initNewWorld(seed: Int) {
        world.generate(seed)
        val s = world.findSpawn()
        player.x = s[0]; player.y = s[1]; player.z = s[2]
        player.vx = 0f; player.vy = 0f; player.vz = 0f
        player.yaw = 0.65f; player.pitch = -0.08f
        player.fly = false
        listener.onFlyChanged(false)
        spawnNPCs(seed)
        spawnCrystals(seed)
        meshDirty = true
    }

    private fun spawnNPCs(seed: Int) {
        npcs.clear()
        val r = SeededRng(seed + 99)
        val skins = intArrayOf(0xFFE0B090.toInt(), 0xFFC68A60.toInt(), 0xFF8D5A3B.toInt())
        val shirts = intArrayOf(
            0xFF3F7FD6.toInt(), 0xFFC44D4D.toInt(), 0xFF4FA860.toInt(),
            0xFFB06AD0.toInt(), 0xFFE0A030.toInt()
        )
        val hairs = intArrayOf(0xFF2B1D14.toInt(), 0xFF6B4226.toInt(), 0xFFD0B060.toInt(), 0xFF222222.toInt())
        repeat(8) { i ->
            val x = WorldConst.CITY_MIN + 8f + r.nextFloat() * (WorldConst.CITY_MAX - WorldConst.CITY_MIN - 16f)
            val z = WorldConst.CITY_MIN + 8f + r.nextFloat() * (WorldConst.CITY_MAX - WorldConst.CITY_MIN - 16f)
            val y = world.topY(x, z).toFloat()
            npcs.add(
                ActorEntity(
                    id = 1000L + i,
                    name = "",
                    skin = skins[r.nextInt(skins.size)],
                    shirt = shirts[r.nextInt(shirts.size)],
                    hair = hairs[r.nextInt(hairs.size)],
                    pants = 0xFF2B3550.toInt(),
                    accentHex = "#9ce27a",
                    x = x,
                    y = y,
                    z = z
                )
            )
        }
    }

    private fun spawnFriendInternal(spec: FriendSpec) {
        val ang = Random.nextFloat() * 6.283f
        val dist = 3f + Random.nextFloat() * 2f
        val fx = (player.x + cos(ang) * dist).coerceIn(2f, WorldConst.N - 2f)
        val fz = (player.z + sin(ang) * dist).coerceIn(2f, WorldConst.N - 2f)
        val fy = world.topY(fx, fz).toFloat()
        friends.add(
            ActorEntity(
                id = spec.id,
                name = spec.name,
                skin = parseColorHex(spec.skin, 0xFFE0B090.toInt()),
                shirt = parseColorHex(spec.shirt, 0xFF4FA860.toInt()),
                hair = parseColorHex(spec.hair, 0xFF2B1D14.toInt()),
                pants = parseColorHex(spec.pants, 0xFF2B3550.toInt()),
                accentHex = spec.shirt,
                x = fx,
                y = fy,
                z = fz
            )
        )
        friendSpecs.add(spec)
        listener.onFriendsChanged(friendSpecs.toList())
    }

    private fun spawnCrystals(seed: Int) {
        crystals.clear()
        crystalsFound = 0
        val r = SeededRng(seed + 777)
        val colors = intArrayOf(
            0xFF38D6FF.toInt(), 0xFFFF5FD2.toInt(), 0xFF7DFF6A.toInt(),
            0xFFFFD54A.toInt(), 0xFFA57BFF.toInt()
        )
        repeat(24) { i ->
            val x: Float
            val z: Float
            if (i < 12) {
                x = WorldConst.CITY_MIN + 3f + r.nextFloat() * (WorldConst.CITY_MAX - WorldConst.CITY_MIN - 6f)
                z = WorldConst.CITY_MIN + 3f + r.nextFloat() * (WorldConst.CITY_MAX - WorldConst.CITY_MIN - 6f)
            } else {
                x = 4f + r.nextFloat() * (WorldConst.N - 8f)
                z = 4f + r.nextFloat() * (WorldConst.N - 8f)
            }
            val y = world.topY(x, z) + 0.7f
            crystals.add(CrystalEntity(x, y, z, colors[r.nextInt(colors.size)], r.nextFloat() * 6.28f))
        }
        listener.onCrystalsChanged(0, crystals.size, false)
    }

    private fun spawnBurst(bx: Int, by: Int, bz: Int, colorInt: Int) {
        repeat(8) {
            particles.add(
                ParticleEntity(
                    x = bx + 0.5f + (Random.nextFloat() - 0.5f) * 0.4f,
                    y = by + 0.5f + (Random.nextFloat() - 0.5f) * 0.4f,
                    z = bz + 0.5f + (Random.nextFloat() - 0.5f) * 0.4f,
                    vx = (Random.nextFloat() - 0.5f) * 4f,
                    vy = 1.5f + Random.nextFloat() * 3f,
                    vz = (Random.nextFloat() - 0.5f) * 4f,
                    rotX = Random.nextFloat() * 3f,
                    rotY = Random.nextFloat() * 3f,
                    colorInt = colorInt,
                    life = 0.45f + Random.nextFloat() * 0.2f
                )
            )
        }
    }

    private fun doBreak() {
        val item = HOTBAR_ITEMS.getOrNull(selectedSlot) ?: return
        if (item is HotbarItem.Axe) swingT = 1f
        val hit = targetHit ?: return
        val b = world.get(hit.x, hit.y, hit.z)
        if (b == WorldConst.AIR) return

        world.set(hit.x, hit.y, hit.z, WorldConst.AIR)
        val pColor = if (item is HotbarItem.Axe) item.def.colorInt else TextureAtlas.particleColorFor(b)
        spawnBurst(hit.x, hit.y, hit.z, pColor)

        // Diamond Axe cleaves an extra adjacent wood/leaves/planks block
        if (item is HotbarItem.Axe && item.def.power >= 4 && b in WorldConst.WOOD_SET) {
            for (d in WorldConst.DIRS) {
                val nx = hit.x + d[0]; val ny = hit.y + d[1]; val nz = hit.z + d[2]
                if (world.inBounds(nx, ny, nz) && world.get(nx, ny, nz) in WorldConst.WOOD_SET) {
                    world.set(nx, ny, nz, WorldConst.AIR)
                    spawnBurst(nx, ny, nz, item.def.colorInt)
                    break
                }
            }
        }
        meshDirty = true
        if (b in WorldConst.ORE_SET) {
            listener.onToast("Mined ${WorldConst.BLOCK_NAME[b] ?: "ore"}!")
        }
    }

    private fun doPlace() {
        val item = HOTBAR_ITEMS.getOrNull(selectedSlot) ?: return
        if (item !is HotbarItem.Block) {
            listener.onToast("Select a block to place (or tap Break to swing axe)")
            return
        }
        val hit = targetHit ?: return
        if (!world.inBounds(hit.px, hit.py, hit.pz)) return
        if (world.get(hit.px, hit.py, hit.pz) != WorldConst.AIR) return
        if (world.overlapsPlayer(hit.px, hit.py, hit.pz, player)) return
        world.set(hit.px, hit.py, hit.pz, item.blockId)
        meshDirty = true
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        worldTime += dt

        while (true) {
            val act = actions.poll() ?: break
            act()
        }

        if (activeInput) {
            var f = -moveStickY
            var s = moveStickX
            val len = hypot2(f, s)
            if (len > 1f) { f /= len; s /= len }
            val sy = sin(player.yaw)
            val cy = cos(player.yaw)
            val wishX = -sy * f + cy * s
            val wishZ = -cy * f - sy * s
            world.stepPlayer(
                player, dt, wishX, wishZ,
                jump = jumpHeld,
                up = jumpHeld,
                down = false,
                onRespawn = { listener.onToast("Respawned at Big City plaza") }
            )
        }

        updateActors(npcs, dt)
        updateActors(friends, dt)
        updateCrystals()
        updateParticles(dt)

        if (swingT > 0f) {
            swingT = max(0f, swingT - dt * 5.5f)
        }

        val cp = cos(player.pitch)
        val dx = -sin(player.yaw) * cp
        val dy = sin(player.pitch)
        val dz = -cos(player.yaw) * cp
        targetHit = world.raycast(player.x, player.y + WorldConst.EYE, player.z, dx, dy, dz, 6.0f)

        if (meshDirty) {
            meshDirty = false
            pendingMesh = VoxelMeshBuilder.build(world)
            meshVersion++
        }
    }

    fun elapsedTime(): Float = worldTime

    private fun updateActors(list: List<ActorEntity>, dt: Float) {
        val n = world.n
        for (a in list) {
            a.animTime += dt
            a.timer -= dt
            if (a.timer <= 0f) {
                a.timer = 1.5f + Random.nextFloat() * 3f
                if (Random.nextFloat() >= 0.3f) a.dir = Random.nextFloat() * (2f * PI.toFloat())
                a.walking = Random.nextFloat() < 0.75f
            }
            var moving = false
            if (a.walking) {
                val nx = a.x + sin(a.dir) * 1.3f * dt
                val nz = a.z + cos(a.dir) * 1.3f * dt
                if (nx > 1f && nz > 1f && nx < n - 1f && nz < n - 1f) {
                    val ty = world.topY(nx, nz)
                    if (abs(ty - a.y) <= 1.01f && world.get(floor(nx).toInt(), ty, floor(nz).toInt()) == WorldConst.AIR) {
                        a.x = nx; a.z = nz; a.y = ty.toFloat()
                        moving = true
                    } else {
                        a.timer = 0f
                    }
                } else {
                    a.timer = 0f
                }
            } else {
                a.y = world.topY(a.x, a.z).toFloat()
            }
            // gentle guard
            if (!moving) a.animTime = a.animTime * 0.9999f
        }
    }

    private fun updateCrystals() {
        var collectedAny = false
        var i = crystals.size - 1
        while (i >= 0) {
            val c = crystals[i]
            if (activeInput &&
                hypot2(player.x - c.x, player.z - c.z) < 1.25f &&
                abs((player.y + 0.9f) - c.y) < 1.95f
            ) {
                crystals.removeAt(i)
                crystalsFound++
                collectedAny = true
                listener.onToast(
                    if (crystals.isNotEmpty()) "Crystal collected!" else "All crystals collected! You win!"
                )
            }
            i--
        }
        if (collectedAny) {
            listener.onCrystalsChanged(crystalsFound, crystalsFound + crystals.size, true)
        }
    }

    private fun updateParticles(dt: Float) {
        var i = particles.size - 1
        while (i >= 0) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeAt(i)
            } else {
                p.vy -= 12f * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
                p.rotX += 5f * dt
                p.rotY += 4f * dt
            }
            i--
        }
    }
}
