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
import java.util.Timer
import java.util.TimerTask
import kotlin.concurrent.thread

/**
 * Mini portal web local: el usuario abre http://IP_DEL_TV:8787 en su celular (o escanea el QR)
 * y escribe ahí lo que la TV le pida (URL M3U, servidor, usuario, contraseña…).
 *
 * El servidor es único para toda la app y sigue encendido entre un campo y el siguiente: la
 * página del celular consulta `/state` cada segundo y se actualiza sola cuando la TV pide otro
 * dato, sin tener que recargar. Lo enviado desde el celular se confirma directo en la TV.
 * Si nadie lo usa durante [IDLE_STOP_MS] se apaga solo.
 *
 * Seguridad: al abrir la app se genera un código aleatorio de 6 dígitos que va en la
 * dirección/QR (`?k=123456`). Sin ese código, `/state` y `/submit` se rechazan, así otro
 * dispositivo de la misma Wi-Fi no puede mandarle texto a la TV.
 */
object WebPortal {
    private const val IDLE_STOP_MS = 5 * 60 * 1000L

    private val lock = Any()
    @Volatile private var server: ServerSocket? = null
    private var watchdog: Timer? = null
    @Volatile private var lastUseMs = 0L

    // Estado del pedido actual (protegido por lock).
    private var seq = 0
    private var active = false
    private var title = ""
    private var hint = ""
    private var onText: ((String) -> Unit)? = null
    /** Código fijo mientras viva la app: un QR ya escaneado sigue sirviendo si el portal se reinicia. */
    private val key: String = String.format(Locale.ROOT, "%06d", java.security.SecureRandom().nextInt(1_000_000))

    val port: Int get() = server?.localPort ?: 0

    /** Asegura que el servidor esté corriendo. Devuelve la URL para el celular o null. */
    fun ensureRunning(): String? {
        synchronized(lock) {
            touch()
            if (server == null || server?.isClosed == true) {
                var socket: ServerSocket? = null
                for (p in 8787..8797) {
                    socket = runCatching { ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(p)) } }.getOrNull()
                    if (socket != null) break
                }
                val s = socket ?: return null
                server = s
                startWatchdog()
                thread(isDaemon = true, name = "lonco-portal") { acceptLoop(s) }
            }
        }
        val ip = lanIp() ?: return null
        val k = synchronized(lock) { key }
        return "http://$ip:$port/?k=$k"
    }

    /** La TV pide un texto: el celular conectado lo verá al instante. */
    fun prompt(title: String, hint: String, onText: (String) -> Unit): String? {
        val url = ensureRunning()
        synchronized(lock) {
            seq += 1
            active = true
            this.title = title
            this.hint = hint
            this.onText = onText
            touch()
        }
        return url
    }

    /** La TV ya no pide nada: el portal queda en espera (y se apaga solo si nadie lo usa). */
    fun idle() {
        synchronized(lock) {
            seq += 1
            active = false
            onText = null
            touch()
        }
    }

    fun stop() {
        synchronized(lock) {
            watchdog?.cancel()
            watchdog = null
            runCatching { server?.close() }
            server = null
            active = false
            onText = null
        }
    }

    private fun touch() {
        lastUseMs = System.currentTimeMillis()
    }

    /** Un solo vigilante por servidor: lo apaga si la TV no pide nada y nadie lo usó en un rato. */
    private fun startWatchdog() {
        watchdog?.cancel()
        watchdog = Timer("lonco-portal-watchdog", true).apply {
            schedule(object : TimerTask() {
                override fun run() {
                    synchronized(lock) {
                        if (!active && System.currentTimeMillis() - lastUseMs > IDLE_STOP_MS) stop()
                    }
                }
            }, 30_000L, 30_000L)
        }
    }

    private fun acceptLoop(s: ServerSocket) {
        while (!s.isClosed) {
            val client = runCatching { s.accept() }.getOrNull() ?: continue
            thread(isDaemon = true, name = "lonco-portal-client") {
                runCatching { handle(client) }
                runCatching { client.close() }
            }
        }
    }

    private fun handle(client: Socket) {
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
        val keyOk = synchronized(lock) { key.isNotEmpty() && queryParam(path, "k") == key }
        when {
            (path.startsWith("/state") || path.startsWith("/submit")) && !keyOk -> {
                respond(output, """{"error":"key"}""", "application/json; charset=utf-8", status = "403 Forbidden")
            }
            method == "GET" && path.startsWith("/state") -> {
                val json = synchronized(lock) {
                    // Un celular conectado mantiene vivo el portal aunque la TV no pida nada.
                    touch()
                    """{"seq":$seq,"active":$active,"title":"${title.json()}","hint":"${hint.json()}"}"""
                }
                respond(output, json, "application/json; charset=utf-8")
            }
            method == "POST" && path.startsWith("/submit") -> {
                contentLength = contentLength.coerceIn(0, 64 * 1024)
                val chars = CharArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val r = input.read(chars, read, contentLength - read)
                    if (r < 0) break
                    read += r
                }
                val fields = String(chars, 0, read).split('&').associate { kv ->
                    val k = kv.substringBefore('=')
                    val v = runCatching { URLDecoder.decode(kv.substringAfter('=', ""), "UTF-8") }.getOrDefault("")
                    k to v
                }
                val text = fields["text"].orEmpty().trim()
                val sentSeq = fields["seq"]?.toIntOrNull()
                // Solo se acepta si corresponde al campo que la TV está pidiendo ahora mismo
                // (evita que, por ejemplo, el usuario termine en el campo de contraseña).
                val callback = synchronized(lock) {
                    if (active && (sentSeq == null || sentSeq == seq) && text.isNotEmpty()) onText else null
                }
                val ok = callback != null
                callback?.invoke(text)
                respond(output, """{"ok":$ok}""", "application/json; charset=utf-8")
            }
            else -> respond(output, page(), "text/html; charset=utf-8")
        }
    }

    private fun queryParam(path: String, name: String): String? =
        path.substringAfter('?', "").split('&').firstOrNull { it.substringBefore('=') == name }
            ?.substringAfter('=', "")
            ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }

    private fun respond(output: OutputStream, body: String, type: String, status: String = "200 OK") {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 $status\r\nContent-Type: $type\r\nCache-Control: no-store\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        output.write(headers.toByteArray(Charsets.US_ASCII))
        output.write(bytes)
        output.flush()
    }

    private fun String.json(): String = buildString {
        for (ch in this@json) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '<' -> append("\\u003c")
                else -> if (ch < ' ') append(String.format(Locale.ROOT, "\\u%04x", ch.code)) else append(ch)
            }
        }
    }

    /** Página única: se actualiza sola consultando /state y envía con fetch (sin recargar). */
    private fun page(): String = """
        <!doctype html><html lang='es'><head><meta charset='utf-8'>
        <meta name='viewport' content='width=device-width,initial-scale=1,viewport-fit=cover,interactive-widget=resizes-content'>
        <meta name='theme-color' content='#0A0C13'>
        <title>Lonco IPTV · Escribe desde tu celular</title>
        <style>
        html,body{margin:0;padding:0;min-height:100%;overflow-x:hidden}
        body{font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;background:linear-gradient(160deg,#11162A,#0A0C13);background-attachment:fixed;color:#F4F7FF;min-height:100vh;min-height:100dvh;box-sizing:border-box}
        main{width:100%;max-width:560px;margin:0 auto;padding:24px 18px calc(32px + env(safe-area-inset-bottom,0px));box-sizing:border-box}
        .brand{display:flex;align-items:center;gap:12px;margin-bottom:18px;font-weight:800;letter-spacing:2px;color:#26E6C3}
        .brand svg{width:44px;height:44px;border-radius:50%;background:#13283A;flex:none}
        h1{font-size:22px;margin:0 0 8px;overflow-wrap:anywhere}
        p{margin:6px 0 14px;color:#A8B1CE;font-size:15px;overflow-wrap:anywhere}
        textarea{width:100%;box-sizing:border-box;border:2px solid #2B3452;border-radius:14px;background:#141929;color:#F4F7FF;padding:14px;font-size:16px;font-family:ui-monospace,Menlo,Consolas,monospace;resize:vertical;outline:none;min-height:96px;display:block}
        textarea:focus{border-color:#26E6C3}
        button{margin-top:14px;width:100%;border:0;border-radius:14px;background:#26E6C3;color:#04201B;font-weight:800;font-size:17px;padding:15px;cursor:pointer;display:block}
        button:disabled{opacity:.45}
        .ok{color:#26E6C3;font-weight:700;font-size:16px;min-height:22px}.err{color:#FF6F7D}
        .muted{color:#8B95B5;font-size:13px}
        .wait{display:flex;align-items:center;gap:10px;color:#8B95B5}
        .dot{width:10px;height:10px;border-radius:50%;background:#26E6C3;animation:p 1.2s infinite}
        @keyframes p{0%,100%{opacity:.25}50%{opacity:1}}
        .flash{animation:f .8s}@keyframes f{0%{background:#1d3a3a}100%{background:transparent}}
        </style></head><body><main>
        <div class='brand'>$LOGO_SVG LONCO IPTV</div>
        <div id='ask' hidden>
          <h1 id='title'></h1>
          <p id='hint' class='muted'></p>
          <form id='f'><textarea id='t' name='text' rows='3' placeholder='Pega o escribe aquí…'></textarea>
          <button id='b' type='submit'>Enviar a la TV</button></form>
        </div>
        <div id='idle' class='wait'><div class='dot'></div><span>Esperando a que la TV pida algo… deja esta página abierta.</span></div>
        <p id='msg' class='ok'></p>
        <p class='muted'>No hace falta recargar: cuando la TV pida otro dato (usuario, contraseña…) aparece aquí solo.</p>
        </main>
        <script>
        var seq=-1,busy=false,lost=0;
        var k=(new URLSearchParams(location.search)).get('k')||'';
        var q='?k='+encodeURIComponent(k);
        var ask=document.getElementById('ask'),idle=document.getElementById('idle'),msg=document.getElementById('msg');
        var t=document.getElementById('t'),b=document.getElementById('b');
        function poll(){
          fetch('/state'+q,{cache:'no-store'}).then(function(r){return r.json()}).then(function(s){
            lost=0;
            if(s.error==='key'){ ask.hidden=true; idle.hidden=true; msg.className='ok err';
              msg.textContent='Falta el código de la TV: escanea el QR o escribe la dirección completa que aparece en la pantalla (con ?k=…).'; return; }
            msg.className='ok'; if(msg.textContent.indexOf('Sin conexión')===0) msg.textContent='';
            if(s.seq!==seq){
              var changed=seq!==-1; seq=s.seq;
              if(s.active){
                document.getElementById('title').textContent=s.title;
                document.getElementById('hint').textContent=s.hint;
                ask.hidden=false; idle.hidden=true; t.value=''; b.disabled=false;
                if(changed){ask.classList.remove('flash');void ask.offsetWidth;ask.classList.add('flash');}
                t.focus();
              } else { ask.hidden=true; idle.hidden=false; }
            }
          }).catch(function(){ if(++lost>3){ msg.className='ok err'; msg.textContent='Sin conexión con la TV. ¿Sigue abierta la app?'; } })
          .finally(function(){ setTimeout(poll,1000); });
        }
        document.getElementById('f').addEventListener('submit',function(e){
          e.preventDefault(); if(busy||!t.value.trim())return; busy=true; b.disabled=true;
          var body='seq='+seq+'&text='+encodeURIComponent(t.value);
          fetch('/submit'+q,{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:body})
            .then(function(r){return r.json()}).then(function(r){
              if(r.error==='key'){ msg.className='ok err'; msg.textContent='Falta el código de la TV: vuelve a escanear el QR.'; b.disabled=false; return; }
              msg.className=r.ok?'ok':'ok err';
              msg.textContent=r.ok?'Listo ✅ Enviado a la TV.':'La TV ya no pedía ese dato. Revisa la pantalla.';
              setTimeout(function(){ b.disabled=false; },3000);
            }).catch(function(){ msg.className='ok err'; msg.textContent='No se pudo enviar. Intenta de nuevo.'; b.disabled=false; })
            .finally(function(){ busy=false; });
        });
        poll();
        </script></body></html>
    """.trimIndent()

    /** Logo del lonco para la página (mismo dibujo que ic_lonco, simplificado). */
    private const val LOGO_SVG =
        "<svg viewBox='0 0 108 108' xmlns='http://www.w3.org/2000/svg'>" +
            "<path fill='#1B1718' d='M54,23C68,23 78,33 78,48C78,62 80,74 82,88L26,88C28,74 30,62 30,48C30,33 40,23 54,23Z'/>" +
            "<path fill='#221C1E' d='M14,108C16,94 26,86 40,83L54,90L68,83C82,86 92,94 94,108Z'/>" +
            "<path fill='#26E6C3' d='M18,97.5C29,95 41,95.5 54,101.2C67,95.5 79,95 90,97.5L91,100.5C80,98.2 68,98.6 54,104.4C40,98.6 28,98.2 17,100.5Z'/>" +
            "<path fill='#9A6747' d='M45,72L63,72L64,86C60,89 57,90 54,90C51,90 48,89 44,86Z'/>" +
            "<path fill='#B9825C' d='M54,30C64.5,30 71,38 71,50C71,55 70.6,59 69.4,63C68,68 65,73 61,76.5C58.6,78.4 56.4,79 54,79C51.6,79 49.4,78.4 47,76.5C43,73 40,68 38.6,63C37.4,59 37,55 37,50C37,38 43.5,30 54,30Z'/>" +
            "<path fill='#1B1718' d='M37.2,46C35.4,52 35.6,62 37.6,72C38.6,77 40.4,82 42.4,86L36,87C33.6,80 32.4,70 32.8,60C33,53 34.2,48 37.2,46ZM70.8,46C72.6,52 72.4,62 70.4,72C69.4,77 67.6,82 65.6,86L72,87C74.4,80 75.6,70 75.2,60C75,53 73.8,48 70.8,46Z'/>" +
            "<path fill='#9E2230' d='M35,42.2C41,38.6 47.4,37 54,37C60.6,37 67,38.6 73,42.2L72.6,47.6C66.6,44.4 60.4,43 54,43C47.6,43 41.4,44.4 35.4,47.6Z'/>" +
            "<circle cx='54' cy='40' r='3.6' fill='#D8DCE3'/>" +
            "<path fill='#1B1718' d='M42,51.2C44.6,49.6 47.8,49.4 50.6,50.2L50.4,51.8C47.8,51.2 45,51.4 42.4,52.6ZM66,51.2C63.4,49.6 60.2,49.4 57.4,50.2L57.6,51.8C60.2,51.2 63,51.4 65.6,52.6Z'/>" +
            "<circle cx='46.7' cy='55.5' r='1.5' fill='#1A1210'/><circle cx='61.3' cy='55.5' r='1.5' fill='#1A1210'/>" +
            "<path fill='#7A4634' d='M49.6,70.2C51.6,69.4 52.8,69.8 54,70.2C55.2,69.8 56.4,69.4 58.4,70.2C56.6,71.4 51.4,71.4 49.6,70.2Z'/>" +
            "</svg>"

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
