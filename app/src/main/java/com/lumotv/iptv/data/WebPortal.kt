package com.lumotv.iptv.data

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Mini portal web local: mientras se escribe un texto en la TV, el usuario puede abrir
 * http://IP_DEL_TV:8787 desde su celular y enviar el texto (p. ej. pegar una URL M3U larga).
 */
class WebPortal {
    private var server: ServerSocket? = null
    private var worker: Thread? = null

    val port: Int get() = server?.localPort ?: 0

    fun start(title: String, hint: String, onText: (String) -> Unit): Boolean {
        stop()
        var socket: ServerSocket? = null
        for (p in 8787..8797) {
            socket = runCatching { ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(p)) } }.getOrNull()
            if (socket != null) break
        }
        val s = socket ?: return false
        server = s
        worker = thread(isDaemon = true, name = "chanta-portal") {
            while (!s.isClosed) {
                val client = runCatching { s.accept() }.getOrNull() ?: continue
                runCatching { handle(client, title, hint, onText) }
                runCatching { client.close() }
            }
        }
        return true
    }

    fun stop() {
        runCatching { server?.close() }
        server = null
    }

    private fun handle(client: Socket, title: String, hint: String, onText: (String) -> Unit) {
        client.soTimeout = 5000
        val input = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
        val requestLine = input.readLine() ?: return
        val parts = requestLine.split(' ')
        val method = parts.getOrNull(0).orEmpty()
        val path = parts.getOrNull(1).orEmpty()
        var contentLength = 0
        while (true) {
            val line = input.readLine() ?: break
            if (line.isEmpty()) break
            if (line.lowercase(Locale.ROOT).startsWith("content-length:")) {
                contentLength = line.substringAfter(':').trim().toIntOrNull() ?: 0
            }
        }
        val output = client.getOutputStream()
        if (method == "POST" && path.startsWith("/submit")) {
            contentLength = contentLength.coerceIn(0, 64 * 1024)
            val chars = CharArray(contentLength)
            var read = 0
            while (read < contentLength) {
                val r = input.read(chars, read, contentLength - read)
                if (r < 0) break
                read += r
            }
            val body = String(chars, 0, read)
            val text = body.split('&')
                .firstOrNull { it.startsWith("text=") }
                ?.substringAfter('=')
                ?.let { URLDecoder.decode(it, "UTF-8") }
                ?.trim()
                .orEmpty()
            if (text.isNotEmpty()) onText(text)
            respond(output, page("¡Enviado!", "<p class='ok'>Listo ✅ El texto llegó a tu TV.</p><p class='muted'>Cierra esta página y confirma en la TV.</p>", title))
        } else {
            respond(output, page("Escribe desde tu celular", "<p class='muted'>${hint.esc()}</p><form method='post' action='/submit'><textarea name='text' autofocus rows='3' placeholder='Pega o escribe aquí…'></textarea><button type='submit'>Enviar a la TV</button></form>", title))
        }
    }

    private fun respond(output: OutputStream, html: String) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        output.write(headers.toByteArray(Charsets.US_ASCII))
        output.write(bytes)
        output.flush()
    }

    private fun String.esc(): String = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun page(status: String, body: String, title: String): String = """
        <!doctype html><html lang='es'><head><meta charset='utf-8'>
        <meta name='viewport' content='width=device-width,initial-scale=1,viewport-fit=cover,interactive-widget=resizes-content'>
        <meta name='theme-color' content='#0A0C13'>
        <title>$status · ${title.esc()}</title>
        <style>
        html,body{margin:0;padding:0;min-height:100%;overflow-x:hidden;overflow-y:auto;-webkit-overflow-scrolling:touch}
        body{font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;background:linear-gradient(160deg,#11162A,#0A0C13);background-attachment:fixed;color:#F4F7FF;min-height:100vh;min-height:100dvh;box-sizing:border-box;touch-action:pan-y}
        main{width:100%;max-width:560px;margin:0 auto;padding:24px 18px calc(32px + env(safe-area-inset-bottom,0px));box-sizing:border-box}
        .brand{display:flex;align-items:center;gap:10px;margin-bottom:18px;font-weight:800;letter-spacing:2px;color:#26E6C3}
        .dot{width:34px;height:34px;border-radius:11px;background:#26E6C3;color:#04201B;display:grid;place-items:center;font-size:19px;letter-spacing:0}
        h1{font-size:22px;margin:0 0 8px;overflow-wrap:anywhere}
        p{margin:6px 0 14px;color:#A8B1CE;font-size:15px;overflow-wrap:anywhere}
        textarea{width:100%;box-sizing:border-box;border:2px solid #2B3452;border-radius:14px;background:#141929;color:#F4F7FF;padding:14px;font-size:16px;font-family:ui-monospace,Menlo,Consolas,monospace;resize:vertical;outline:none;min-height:96px;display:block}
        textarea:focus{border-color:#26E6C3}
        button{margin-top:14px;margin-bottom:8px;width:100%;border:0;border-radius:14px;background:#26E6C3;color:#04201B;font-weight:800;font-size:17px;padding:15px;cursor:pointer;touch-action:manipulation;display:block}
        .ok{color:#26E6C3;font-weight:700;font-size:18px}.muted{color:#8B95B5;font-size:13px}
        </style></head><body><main>
        <div class='brand'><div class='dot'>C</div>CHANTA IPTV</div>
        <h1>${title.esc()}</h1>
        $body
        </main></body></html>
    """.trimIndent()

    companion object {
        fun lanIp(): String? = runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) return@runCatching addr.hostAddress
                }
            }
            null
        }.getOrNull()
    }
}