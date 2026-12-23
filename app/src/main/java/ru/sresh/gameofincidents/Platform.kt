package ru.sresh.gameofincidents

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

const val OFFICIAL = "https://game.fadeinflames.xyz"
const val LEGACY_OFFICIAL = "https://game.sresh.ru"
fun migrateSavedServer(server: String?): String? = if (server == LEGACY_OFFICIAL) OFFICIAL else server
fun migratedServerList(servers: Set<String>): Set<String> =
    servers.mapTo(mutableSetOf()) { if (it == LEGACY_OFFICIAL) OFFICIAL else it }

private val contentPath = Regex("/(scenarios|sessions)/[a-zA-Z0-9_-]+")
fun isOfficialContentLink(link: String): Boolean {
    val url = link.substringBefore('#').substringBefore('?')
    return url.startsWith(OFFICIAL) && contentPath.matches(url.removePrefix(OFFICIAL))
}

fun origin(raw: String): String {
    val input = raw.trim()
    require(input.matches(Regex("https://[^/?#@\\\\\\s]+/?")))
    val url = input.toHttpUrl()
    require(url.isHttps && url.encodedPath == "/" && url.query == null && url.fragment == null)
    return url.toString().removeSuffix("/")
}

fun segment(value: String) = value.also { require(it.matches(Regex("[a-zA-Z0-9_-]+"))) }

class Vault(context: Context, private val server: String) {
    private val store = context.getSharedPreferences("access", Context.MODE_PRIVATE)
    private val key: SecretKey by lazy {
        val alias = "goi-cookie-v1"
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        keys.getKey(alias, null) as? SecretKey ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setKeySize(256)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }

    fun save(cookie: Cookie) {
        require(cookie.name == "wom_session" && cookie.secure && cookie.httpOnly && cookie.matches(server.toHttpUrl()))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(server.toByteArray())
        val data = cipher.iv + cipher.doFinal((cookie.expiresAt.toString() + ":" + cookie.value).toByteArray())
        check(store.edit().putString(server, Base64.encodeToString(data, Base64.NO_WRAP)).commit())
    }

    fun read(): String? {
        val value = store.getString(server, null) ?: return null
        return runCatching {
            val data = Base64.decode(value, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, data, 0, 12))
            cipher.updateAAD(server.toByteArray())
            val clear = String(cipher.doFinal(data, 12, data.size - 12))
            check(clear.substringBefore(':').toLong() > System.currentTimeMillis())
            "wom_session=" + clear.substringAfter(':')
        }.getOrNull()
    }

    fun erase() { store.edit().remove(server).apply() }
}

class HttpFailure(val status: Int, val reason: String) : IOException()
class UnsupportedServer : IOException()
fun obj(vararg pairs: Pair<String, Any>) = JSONObject(mapOf(*pairs))
fun JSONObject.str(key: String) = if (isNull(key)) "" else optString(key)
fun JSONObject.list(key: String): List<JSONObject> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
}

class Platform(context: Context, val server: String, val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).pingInterval(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS).build()) {
    val vault = Vault(context, server)

    suspend fun api(path: String, data: JSONObject? = null, delete: Boolean = false): JSONObject =
        withContext(Dispatchers.IO) {
            require(path.startsWith("/api/"))
            val login = path == "/api/auth/login" || path == "/api/auth/register"
            val request = Request.Builder().url(server + path).header("Origin", server)
            if (!login) vault.read()?.let { request.header("Cookie", it) }
            if (delete) request.delete()
            else if (data != null) request.post(data.toString().toRequestBody("application/json".toMediaType()))
            client.newCall(request.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.code >= 500) throw IOException("Server returned ${response.code}")
                val body = runCatching { JSONObject(raw) }.getOrElse { throw UnsupportedServer() }
                val versioned = path.startsWith("/api/v1/")
                if (versioned && body.optInt("version") != 1) throw UnsupportedServer()
                if (!response.isSuccessful) {
                    throw HttpFailure(response.code, body.optJSONObject("error")?.str("message") ?: body.str("error"))
                }
                if (login) {
                    val cookie = Cookie.parseAll(response.request.url, response.headers).single { it.name == "wom_session" }
                    vault.save(cookie)
                }
                if (versioned) body.getJSONObject("data") else body
            }
        }

    var socketOrigin = server
        private set
    suspend fun me() = api("/api/v1/me").also { info ->
        socketOrigin = info.str("terminalOrigin").takeIf { it.isNotBlank() }?.let(::origin) ?: server
    }
    suspend fun session(id: String) = api("/api/sessions/" + segment(id))
    suspend fun materials(id: String) = api("/api/v1/sessions/" + segment(id) + "/materials")
    suspend fun warmups() = api("/api/v1/warmups")
    suspend fun warmupQuestion(id: String, variant: String) = api(
        "/api/v1/warmups?id=" + android.net.Uri.encode(id) + "&variant=" + android.net.Uri.encode(variant))
    suspend fun warmupAnswer(payload: JSONObject) = api("/api/v1/warmups", payload)
}
