package com.example.data

import android.content.Context
import com.example.game.PlayerProfile
import com.example.game.WorldConst
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class SavedWorldData(
    val blocks: ByteArray,
    val seed: Int,
    val px: Float,
    val py: Float,
    val pz: Float,
    val yaw: Float,
    val pitch: Float,
    val profile: PlayerProfile
)

data class SavedRating(val stars: Int, val comment: String, val timestampMillis: Long)

/**
 * 100% offline, zero-permission app-private storage for Mahesh World saves,
 * player customization profile, and local rating feedback.
 */
class WorldStorage(context: Context) {
    private val appCtx = context.applicationContext
    private val prefs = appCtx.getSharedPreferences("mahesh_prefs", Context.MODE_PRIVATE)
    private val worldFile = File(appCtx.filesDir, "mahesh_world_v1.bin.gz")

    fun saveProfile(profile: PlayerProfile) {
        prefs.edit()
            .putString("profile_name", profile.name.ifBlank { "Player" }.take(16))
            .putString("profile_shirt", safeHex(profile.shirt, "#3f7fd6"))
            .putString("profile_pants", safeHex(profile.pants, "#2b3550"))
            .putString("profile_skin", safeHex(profile.skin, "#e0b090"))
            .putString("profile_hair", safeHex(profile.hair, "#2b1d14"))
            .apply()
    }

    fun loadProfile(): PlayerProfile = PlayerProfile(
        name = prefs.getString("profile_name", "Player")?.ifBlank { "Player" } ?: "Player",
        shirt = safeHex(prefs.getString("profile_shirt", null), "#3f7fd6"),
        pants = safeHex(prefs.getString("profile_pants", null), "#2b3550"),
        skin = safeHex(prefs.getString("profile_skin", null), "#e0b090"),
        hair = safeHex(prefs.getString("profile_hair", null), "#2b1d14")
    )

    fun saveRating(stars: Int, comment: String): SavedRating {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putInt("rating_stars", stars.coerceIn(1, 5))
            .putString("rating_comment", comment.trim().take(400))
            .putLong("rating_time", now)
            .apply()
        return SavedRating(stars.coerceIn(1, 5), comment.trim().take(400), now)
    }

    fun loadRating(): SavedRating? {
        val stars = prefs.getInt("rating_stars", 0)
        if (stars !in 1..5) return null
        return SavedRating(
            stars = stars,
            comment = prefs.getString("rating_comment", "") ?: "",
            timestampMillis = prefs.getLong("rating_time", 0L)
        )
    }

    fun saveWorld(data: SavedWorldData): Boolean = try {
        val tmp = File(appCtx.filesDir, "mahesh_world_v1.bin.gz.tmp")
        DataOutputStream(GZIPOutputStream(FileOutputStream(tmp))).use { out ->
            out.writeInt(WorldConst.N)
            out.writeInt(WorldConst.H)
            out.writeInt(data.seed)
            out.writeFloat(data.px)
            out.writeFloat(data.py)
            out.writeFloat(data.pz)
            out.writeFloat(data.yaw)
            out.writeFloat(data.pitch)
            out.writeUTF(data.profile.name.ifBlank { "Player" }.take(16))
            out.writeUTF(safeHex(data.profile.shirt, "#3f7fd6"))
            out.writeUTF(safeHex(data.profile.pants, "#2b3550"))
            out.writeUTF(safeHex(data.profile.skin, "#e0b090"))
            out.writeUTF(safeHex(data.profile.hair, "#2b1d14"))
            out.writeInt(data.blocks.size)
            out.write(data.blocks)
        }
        if (worldFile.exists()) worldFile.delete()
        tmp.renameTo(worldFile)
        saveProfile(data.profile)
        true
    } catch (_: Exception) {
        false
    }

    fun loadWorld(): SavedWorldData? {
        if (!worldFile.exists()) return null
        return try {
            DataInputStream(GZIPInputStream(FileInputStream(worldFile))).use { input ->
                val n = input.readInt()
                val h = input.readInt()
                if (n != WorldConst.N || h != WorldConst.H) return null
                val seed = input.readInt()
                val px = input.readFloat()
                val py = input.readFloat()
                val pz = input.readFloat()
                val yaw = input.readFloat()
                val pitch = input.readFloat()
                val profile = PlayerProfile(
                    name = input.readUTF().ifBlank { "Player" }.take(16),
                    shirt = safeHex(input.readUTF(), "#3f7fd6"),
                    pants = safeHex(input.readUTF(), "#2b3550"),
                    skin = safeHex(input.readUTF(), "#e0b090"),
                    hair = safeHex(input.readUTF(), "#2b1d14")
                )
                val len = input.readInt()
                if (len != n * n * h) return null
                val blocks = ByteArray(len)
                input.readFully(blocks)
                SavedWorldData(blocks, seed, px, py, pz, yaw, pitch, profile)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun hasSavedWorld(): Boolean = worldFile.exists()

    private fun safeHex(value: String?, fallback: String): String {
        val v = value?.trim() ?: return fallback
        return if (Regex("^#[0-9a-fA-F]{6}$").matches(v)) v else fallback
    }
}
