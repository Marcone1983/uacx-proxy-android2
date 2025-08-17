package net.growverse.uacxproxy

import android.app.*
import android.content.*
import android.os.*
import androidx.core.app.NotificationCompat
import okhttp3.*
import okio.IOException
import java.io.*
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

class ProxyService : Service() {
  private val executor = Executors.newCachedThreadPool()
  @Volatile private var running = false
  private var serverThread: Thread? = null

  // Endpoint fisso (TUO)
  private val ENDPOINT = "https://grjhpkndqrkewluxazvl.supabase.co/functions/v1/uacx-cache"

  override fun onBind(intent: Intent?) = null

  override fun onCreate() {
    super.onCreate()
    startForeground()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (!running) {
      running = true
      serverThread = Thread { runProxy() }.also { it.start() }
    }
    return START_STICKY
  }

  override fun onDestroy() {
    running = false
    serverThread?.interrupt()
    executor.shutdownNow()
    super.onDestroy()
  }

  private fun startForeground() {
    val chId = "uacx_proxy"
    val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
    if (nm.getNotificationChannel(chId) == null) {
      nm.createNotificationChannel(NotificationChannel(chId, "UACX Proxy", NotificationManager.IMPORTANCE_MIN))
    }
    val notif = NotificationCompat.Builder(this, chId)
      .setContentTitle("UACX Proxy in esecuzione")
      .setContentText("Ascolto su 127.0.0.1:8888")
      .setSmallIcon(android.R.drawable.stat_sys_upload_done)
      .build()
    startForeground(1, notif)
  }

  private fun runProxy() {
    val server = ServerSocket(8888, 128, java.net.InetAddress.getByName("127.0.0.1"))
    val prefs = getSharedPreferences("cfg", Context.MODE_PRIVATE)
    val client = OkHttpClient.Builder().build()

    while (running) {
      val socket = try { server.accept() } catch (_: Throwable) { break }
      executor.submit {
        socket.use {
          it.soTimeout = 30000
          val inBuf = BufferedInputStream(it.getInputStream())
          val out = BufferedOutputStream(it.getOutputStream())
          try {
            handleConnection(inBuf, out, client, prefs)
          } catch (_: Throwable) {
            try { out.flush() } catch (_: Throwable) {}
          }
        }
      }
    }
    try { server.close() } catch (_: Throwable) {}
  }

  private fun handleConnection(
    input: BufferedInputStream,
    out: BufferedOutputStream,
    client: OkHttpClient,
    prefs: SharedPreferences
  ) {
    val reader = BufferedReader(InputStreamReader(input))
    val requestLine = reader.readLine() ?: return
    val parts = requestLine.split(" ")
    if (parts.size < 3) return
    val method = parts[0]
    var uri = parts[1]

    // Leggi header
    val headers = linkedMapOf<String,String>()
    while (true) {
      val line = reader.readLine() ?: break
      if (line.isEmpty()) break
      val idx = line.indexOf(':')
      if (idx > 0) {
        val k = line.substring(0, idx).trim()
        val v = line.substring(idx+1).trim()
        headers[k.lowercase()] = v
      }
    }

    if (method.equals("CONNECT", true)) {
      // TUNNEL HTTPS (compatibilità massima, no cache)
      val hostPort = uri.split(":")
      val host = hostPort[0]
      val port = hostPort.getOrNull(1)?.toIntOrNull() ?: 443
      // 200 Connection Established
      out.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
      out.flush()

      // Piping tra client <-> server remoto
      val remote = Socket(host, port)
      val toRemote = Thread {
        input.copyTo(remote.getOutputStream())
        try { remote.shutdownOutput() } catch (_: Throwable) {}
      }
      val fromRemote = Thread {
        remote.getInputStream().copyTo(out)
        try { out.flush() } catch (_: Throwable) {}
      }
      toRemote.start(); fromRemote.start()
      toRemote.join(); fromRemote.join()
      try { remote.close() } catch (_: Throwable) {}
      return
    }

    // HTTP proxy absolute-form o origin-form + Host
    if (!uri.startsWith("http")) {
      val host = headers["host"] ?: return
      uri = "http://$host$uri"
    }

    val builder = Request.Builder()
      .url(ENDPOINT)
      .header("X-Target-Url", uri)

    // Passa Authorization se presente (per eventuale seed) + Content-Type
    headers["authorization"]?.let { builder.header("Authorization", it) }
    headers["content-type"]?.let { builder.header("Content-Type", it) }

    // Token federato opzionale
    val writeToken = prefs.getString("write_token","")?.trim()
    if (!writeToken.isNullOrEmpty()) {
      builder.header("X-UAC-Federated-Token", writeToken)
    }

    // Body?
    val bodyBytes = input.available().takeIf { it > 0 }?.let { input.readNBytes(it) } ?: ByteArray(0)
    val body: RequestBody? = if (method.equals("GET",true) || method.equals("HEAD",true)) null
                             else bodyBytes.let { RequestBody.create(null, it) }

    val req = if (body==null) builder.method(method, null).build()
              else builder.method(method, body).build()

    client.newCall(req).execute().use { resp ->
      // Status line
      out.write("HTTP/1.1 ${resp.code} ${resp.message}\r\n".toByteArray())
      // Headers
      for ((k,v) in resp.headers) {
        if (!k.equals("Connection", true)) {
          out.write("$k: $v\r\n".toByteArray())
        }
      }
      out.write("Connection: close\r\n".toByteArray())
      out.write("\r\n".toByteArray())
      // Body
      resp.body?.byteStream()?.copyTo(out)
      out.flush()
    }
  }

  companion object {
    fun start(ctx: Context) {
      val i = Intent(ctx, ProxyService::class.java)
      if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
    }
    fun stop(ctx: Context) {
      ctx.stopService(Intent(ctx, ProxyService::class.java))
    }
  }
}
