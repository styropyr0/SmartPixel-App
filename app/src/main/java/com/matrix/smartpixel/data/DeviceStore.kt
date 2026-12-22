package com.matrix.smartpixel.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import com.matrix.smartpixel.net.PlaylistItem
import com.matrix.smartpixel.net.SpxCrypto
import com.matrix.smartpixel.net.Transport
import com.matrix.smartpixel.ui.theme.ThemeChoice
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject

data class SavedDevice(
    val id: String,
    val name: String,
    val host: String,
    val transport: Transport,
    val key: ByteArray,
    val width: Int,
    val height: Int
)

class DeviceStore(context: Context) {
    private val prefs = context.getSharedPreferences("devices", Context.MODE_PRIVATE)

    fun load(): List<SavedDevice> {
        val raw = prefs.getString("list", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val key = unwrap(o.getString("key")) ?: return@mapNotNull null
                SavedDevice(
                    o.getString("id"), o.getString("name"), o.getString("host"),
                    runCatching { Transport.valueOf(o.getString("transport")) }.getOrDefault(Transport.UDP),
                    key, o.optInt("w", 16), o.optInt("h", 16)
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(devices: List<SavedDevice>) {
        val arr = JSONArray()
        for (d in devices) {
            arr.put(
                JSONObject().put("id", d.id).put("name", d.name).put("host", d.host).put("transport", d.transport.name)
                    .put("key", wrap(d.key)).put("w", d.width).put("h", d.height)
            )
        }
        prefs.edit { putString("list", arr.toString()) }
    }

    var lastDevice: String?
        get() = prefs.getString("last", null)
        set(value) = prefs.edit { putString("last", value) }

    var theme: ThemeChoice
        get() = ThemeChoice.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeChoice.SYSTEM
        set(value) = prefs.edit { putString("theme", value.name) }

    var savedColors: List<Int>
        get() = prefs.getString("colors", null)?.split(",")?.mapNotNull { it.toIntOrNull(16) }
            ?: listOf(0x000000, 0xFFFFFF, 0xFF0000, 0x00FF00, 0x0000FF, 0xFF7A00)
        set(value) = prefs.edit { putString("colors", value.joinToString(",") { it.toString(16) }) }

    fun playlistNames(device: String): List<Pair<PlaylistItem, String>> = try {
        val arr = JSONArray(prefs.getString("playlist_$device", null) ?: "[]")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            PlaylistItem(o.getInt("effect"), o.getInt("seconds"), o.getInt("speed"), o.getInt("intensity"), o.getInt("palette")) to o.getString("name")
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun savePlaylistNames(device: String, items: List<Pair<PlaylistItem, String>>) {
        val arr = JSONArray()
        for ((item, name) in items) {
            arr.put(
                JSONObject().put("effect", item.effect).put("seconds", item.seconds).put("speed", item.speed)
                    .put("intensity", item.intensity).put("palette", item.palette).put("name", name)
            )
        }
        prefs.edit { putString("playlist_$device", arr.toString()) }
    }

    fun forgetPlaylistNames(device: String) = prefs.edit { remove("playlist_$device") }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun wrap(key: ByteArray): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val sealed = cipher.iv + cipher.doFinal(key)
        return Base64.encodeToString(sealed, Base64.NO_WRAP)
    }

    private fun unwrap(text: String): ByteArray? = try {
        val data = Base64.decode(text, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, data, 0, 12))
        cipher.doFinal(data, 12, data.size - 12).takeIf { it.size == SpxCrypto.KEY_SIZE }
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val KEY_ALIAS = "smartpixel_pairing_keys"
    }
}
