package com.example.tvremote

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.compose.runtime.*
import okhttp3.*
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.URLEncoder
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import kotlin.concurrent.thread

data class TvApp(val name: String, val id: String)

class TvClient(context: Context) {
    private val prefs = context.getSharedPreferences("tv", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private var ws: WebSocket? = null
    private var client: OkHttpClient? = null

    var ip by mutableStateOf(prefs.getString("ip", "") ?: "")
    var name by mutableStateOf(prefs.getString("name", "AndroidRemote") ?: "AndroidRemote")
    var mac by mutableStateOf(prefs.getString("mac", "") ?: "")
    var secure by mutableStateOf(prefs.getBoolean("secure", true))
    var deepLink by mutableStateOf(prefs.getBoolean("deepLink", true))
    var restLaunch by mutableStateOf(prefs.getBoolean("restLaunch", true))
    var connected by mutableStateOf(false)
    var status by mutableStateOf("Not connected")
    val log = mutableStateListOf<String>()
    val apps = mutableStateListOf<TvApp>()

    // Starter list. Only Netflix and YouTube IDs are widely confirmed; verify the others on your
    // own TV with the console command `status <id>` (HTTP 200 + app name = valid).
    private val defaults = listOf(
        TvApp("Netflix", "11101200001"), TvApp("YouTube", "111299001912"),
        TvApp("Prime Video", "3201910019365"), TvApp("Disney+", "3201901017640"),
        TvApp("Spotify", "3201606009684")
    )

    init {
        val saved = prefs.getString("apps", null)
        if (saved != null) {
            try {
                val arr = JSONArray(saved)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i); apps.add(TvApp(o.getString("name"), o.getString("id")))
                }
            } catch (_: Exception) { apps.addAll(defaults) }
        } else apps.addAll(defaults)
    }

    fun log(s: String) = main.post {
        log.add(s)
        while (log.size > 300) log.removeAt(0)
    }

    fun saveSettings() {
        prefs.edit().putString("ip", ip.trim()).putString("name", name.trim().ifEmpty { "AndroidRemote" })
            .putString("mac", mac.trim()).putBoolean("secure", secure).putBoolean("deepLink", deepLink).putBoolean("restLaunch", restLaunch).apply()
    }

    private fun saveApps() {
        val arr = JSONArray()
        apps.forEach { arr.put(JSONObject().put("name", it.name).put("id", it.id)) }
        prefs.edit().putString("apps", arr.toString()).apply()
    }

    fun forgetToken() { prefs.edit().remove("token:${ip.trim()}").apply(); log("token removed") }

    fun connect() {
        val host = ip.trim()
        if (host.isEmpty()) { status = "Enter the TV IP in Setup"; return }
        disconnect()
        val token = prefs.getString("token:$host", "") ?: ""
        val nameB64 = URLEncoder.encode(Base64.encodeToString(name.toByteArray(), Base64.NO_WRAP), "UTF-8")
        val scheme = if (secure) "wss" else "ws"
        val port = if (secure) 8002 else 8001
        var url = "$scheme://$host:$port/api/v2/channels/samsung.remote.control?name=$nameB64"
        if (token.isNotEmpty()) url += "&token=$token"

        val b = OkHttpClient.Builder().pingInterval(10, TimeUnit.SECONDS).readTimeout(0, TimeUnit.MILLISECONDS)
        if (secure) {
            // The TV uses a self-signed certificate; trust it, but only for the TV's own address.
            val tm = object : X509TrustManager {
                override fun checkClientTrusted(c: Array<X509Certificate>, a: String) {}
                override fun checkServerTrusted(c: Array<X509Certificate>, a: String) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            }
            val ctx = SSLContext.getInstance("TLS").apply { init(null, arrayOf(tm), SecureRandom()) }
            b.sslSocketFactory(ctx.socketFactory, tm).hostnameVerifier { h, _ -> h == host }
        }
        client = b.build()
        status = if (token.isEmpty()) "Connecting - accept the prompt on the TV" else "Connecting..."
        log("connect $scheme://$host:$port" + if (token.isEmpty()) " (no token)" else " (saved token)")
        ws = client!!.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                log("<- $text")
                try {
                    val m = JSONObject(text)
                    when (m.optString("event")) {
                        "ms.channel.connect" -> main.post {
                            m.optJSONObject("data")?.optString("token")?.takeIf { it.isNotEmpty() }
                                ?.let { prefs.edit().putString("token:$host", it).apply() }
                            connected = true; status = "Connected to $host"
                        }
                        "ms.channel.unauthorized" -> main.post { status = "TV denied access" }
                        "ed.installedApp.get" -> {
                            val arr = m.optJSONObject("data")?.optJSONArray("data")
                            if (arr != null && arr.length() > 0) main.post {
                                val list = (0 until arr.length()).map { arr.getJSONObject(it) }
                                    .filter { it.has("appId") && it.has("name") }
                                    .map { TvApp(it.getString("name"), it.getString("appId")) }
                                    .sortedBy { it.name.lowercase() }
                                apps.clear(); apps.addAll(list); saveApps()
                                log("loaded ${list.size} apps")
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, r: Response?) {
                log("error: ${t.message}")
                main.post { if (webSocket === ws) { connected = false; status = "Failed: ${t.message}" } }
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                main.post { if (webSocket === ws) { connected = false; status = "Disconnected" } }
            }
        })
    }

    fun disconnect() {
        ws?.close(1000, null); ws = null; connected = false; status = "Not connected"
    }

    fun sendRaw(json: String, quiet: Boolean = false): Boolean {
        val s = ws
        if (s == null || !connected) { if (!quiet) log("! not connected"); return false }
        if (!quiet) log("-> $json")
        return s.send(json)
    }

    fun sendKey(key: String) = sendRaw(
        """{"method":"ms.remote.control","params":{"Cmd":"Click","DataOfCmd":"$key","Option":"false","TypeOfRemote":"SendRemoteKey"}}""", quiet = true)

    private val http = OkHttpClient.Builder().connectTimeout(4, TimeUnit.SECONDS).readTimeout(4, TimeUnit.SECONDS).build()

    /** Plain HTTP call to the TV's REST API (port 8001). Result is printed in the console. */
    fun rest(method: String, path: String) {
        val host = ip.trim()
        if (host.isEmpty()) { log("! set the TV IP first"); return }
        val url = "http://$host:8001/api/v2/$path"
        log("-> $method $url")
        thread {
            try {
                val b = Request.Builder().url(url)
                if (method == "POST") b.post(ByteArray(0).toRequestBody()) else b.get()
                http.newCall(b.build()).execute().use { log("<- HTTP ${it.code} ${it.body?.string()?.take(800)}") }
            } catch (e: Exception) { log("error: ${e.message}") }
        }
    }

    /** Comma-separated keys and delays in ms, e.g. KEY_HOME,800,KEY_RIGHT,KEY_ENTER */
    fun runMacro(seq: String) {
        log("-> macro $seq")
        thread {
            for (t in seq.split(",").map { it.trim() }.filter { it.isNotEmpty() }) {
                val n = t.toLongOrNull()
                if (n != null) Thread.sleep(n) else { sendKey(t.uppercase()); Thread.sleep(350) }
            }
        }
    }

    fun launch(id: String): Boolean {
        if (id.startsWith("KEY_", ignoreCase = true)) { runMacro(id); return true }
        if (restLaunch) { rest("POST", "applications/$id"); return true }
        return sendRaw(
            """{"method":"ms.channel.emit","params":{"event":"ed.apps.launch","to":"host","data":{"action_type":"${if (deepLink) "DEEP_LINK" else "NATIVE_LAUNCH"}","appId":"$id","metaData":""}}}""")
    }

    fun getApps() = sendRaw("""{"method":"ms.channel.emit","params":{"event":"ed.installedApp.get","to":"host"}}""")

    fun addApp(a: TvApp) { apps.removeAll { it.id == a.id }; apps.add(a); saveApps() }
    fun removeApp(a: TvApp) { apps.remove(a); saveApps() }
    fun resetApps() { apps.clear(); apps.addAll(defaults); saveApps() }

    fun wake() {
        try {
            val m = mac.split(":", "-").map { it.trim().toInt(16).toByte() }
            require(m.size == 6) { "MAC must have 6 parts" }
            val packet = ByteArray(6) { 0xFF.toByte() } + (1..16).flatMap { m }.toByteArray()
            val target = ip.trim().substringBeforeLast('.') + ".255"
            log("wake-on-lan -> $mac via $target")
            thread {
                try {
                    DatagramSocket().use {
                        it.broadcast = true
                        it.send(DatagramPacket(packet, packet.size, InetAddress.getByName(target), 9))
                    }
                } catch (e: Exception) { log("wol error: ${e.message}") }
            }
        } catch (e: Exception) { log("wol: set a valid MAC in Setup (${e.message})") }
    }

    /** Console input: raw JSON, or the shortcuts listed by "help". */
    fun runCommand(line: String) {
        val t = line.trim()
        when {
            t.isEmpty() -> {}
            t.startsWith("{") -> try { JSONObject(t); sendRaw(t) } catch (e: Exception) { log("! invalid JSON: ${e.message}") }
            t.startsWith("key ") -> { log("-> key ${t.drop(4)}"); sendKey(t.drop(4).trim()) }
            t.startsWith("launch ") -> launch(t.drop(7).trim())
            t == "apps" -> getApps()
            t == "info" -> rest("GET", "")
            t.startsWith("status ") -> rest("GET", "applications/${t.drop(7).trim()}")
            t.startsWith("rest ") -> rest("POST", "applications/${t.drop(5).trim()}")
            t.startsWith("keys ") -> runMacro(t.drop(5))
            t == "wake" -> wake()
            t == "connect" -> connect()
            t == "clear" -> log.clear()
            t == "help" -> log("commands:\n  {json}        send raw JSON\n  key KEY_MUTE  send a remote key\n  launch <id>   launch an app\n  apps          list installed apps (WebSocket)\n  info          GET TV info over HTTP\n  status <id>   is this app ID known to the TV?\n  rest <id>     launch an app over HTTP\n  keys A,800,B  key macro (numbers = delay ms)\n  wake          Wake-on-LAN\n  connect | clear | help")
            else -> log("! unknown command, type help")
        }
    }
}
