package com.lumotv.iptv.data.update

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import com.lumotv.iptv.data.model.DEFAULT_USER_AGENT
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Estado observable del sistema de actualizaciones. */
sealed interface UpdateState {
    /** Aún no se ha revisado GitHub en esta sesión. */
    data object Idle : UpdateState

    /** Consultando la última release de GitHub. */
    data object Checking : UpdateState

    /** La versión instalada es la más nueva publicada. */
    data class UpToDate(val checkedAt: Long) : UpdateState

    /** Hay una versión más nueva publicada en GitHub. */
    data class Available(val release: AppRelease) : UpdateState

    /** Descargando el APK de la nueva versión. */
    data class Downloading(
        val release: AppRelease,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateState

    /** APK descargado; ya se abrió el instalador o está listo para abrirlo de nuevo. */
    data class ReadyToInstall(val release: AppRelease, val apkPath: String) : UpdateState

    /** Falta permitir "instalar apps desconocidas" para Lonco IPTV; se abrió la pantalla de Ajustes. */
    data class NeedsPermission(val release: AppRelease, val apkPath: String) : UpdateState

    /** Falló la consulta o la descarga. [manual] indica si el usuario lo pidió desde Ajustes. */
    data class Failed(val release: AppRelease?, val message: String, val manual: Boolean) : UpdateState
}

/**
 * Autoactualización desde GitHub Releases: consulta la última release, compara con la versión
 * instalada, descarga el APK y abre el instalador de Android (con el permiso de fuentes desconocidas).
 */
class UpdateManager(context: Context) {

    private val appContext: Context = context.applicationContext
    private val prefs = appContext.getSharedPreferences("lumo_prefs", Context.MODE_PRIVATE)

    private val checkClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.MINUTES)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _skippedVersion = MutableStateFlow(prefs.getString(KEY_SKIPPED, null))
    /** Versión que el usuario decidió posponer desde el aviso de Inicio (sigue disponible en Ajustes). */
    val skippedVersion: StateFlow<String?> = _skippedVersion.asStateFlow()

    private val _autoEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUTO, true))
    /** Si está activado, la app revisa GitHub sola al abrirse (y cada 6 h al volver a ella). */
    val autoEnabled: StateFlow<Boolean> = _autoEnabled.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var attached = false

    @Suppress("DEPRECATION")
    private val installedVersionCache: String by lazy {
        runCatching {
            appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "0"
    }

    /** Versión instalada según el PackageManager (p. ej. "1.2.1"). */
    val installedVersion: String get() = installedVersionCache

    // IMPORTANTE: este init debe ir DESPUÉS de todas las propiedades que usa (Kotlin inicializa en
    // orden de declaración). En v1.3.0/v1.3.1 estaba antes de installedVersionCache y, si había un
    // aviso guardado, la app se cerraba al abrir. Además, un estado guardado dañado nunca debe
    // impedir que la app arranque: si falla, se borra y se sigue.
    init {
        runCatching { restorePersistedState() }.onFailure {
            runCatching { prefs.edit().remove(KEY_AVAILABLE).apply() }
            _state.value = UpdateState.Idle
        }
    }

    /**
     * Registra callbacks de ciclo de vida: al volver a la app reintenta instalar si ya se concedió
     * el permiso de fuentes desconocidas, y revisa GitHub automáticamente si pasó el intervalo.
     * Es idempotente: llamarlo varias veces no duplica callbacks.
     */
    fun attach(application: Application) {
        if (attached) return
        attached = true
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                when (val current = _state.value) {
                    is UpdateState.NeedsPermission -> {
                        if (canInstallPackages()) installApk(current.release, File(current.apkPath))
                    }
                    is UpdateState.Checking, is UpdateState.Downloading, is UpdateState.ReadyToInstall -> Unit
                    else -> checkIfStale()
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    /** Activa o desactiva las revisiones automáticas de GitHub (la búsqueda manual siempre funciona). */
    fun setAutoEnabled(enabled: Boolean) {
        if (_autoEnabled.value == enabled) return
        _autoEnabled.value = enabled
        prefs.edit().putBoolean(KEY_AUTO, enabled).apply()
    }

    /** Revisa GitHub en segundo plano solo si están activas las automáticas y pasó [STALE_MS]. */
    fun checkIfStale() {
        if (!_autoEnabled.value) return
        val current = _state.value
        if (current is UpdateState.ReadyToInstall || current is UpdateState.NeedsPermission) return
        val last = prefs.getLong(KEY_LAST_CHECK, 0L)
        if (System.currentTimeMillis() - last < STALE_MS) return
        check(manual = false)
    }

    /** Consulta la última release publicada. [manual] = true cuando el usuario pulsa "Buscar actualización". */
    fun check(manual: Boolean = false) {
        if (checkJob?.isActive == true || downloadJob?.isActive == true) return
        val previous = _state.value
        if (!manual && (previous is UpdateState.ReadyToInstall || previous is UpdateState.NeedsPermission)) return
        checkJob = scope.launch {
            _state.value = UpdateState.Checking
            try {
                val json = fetchLatestJson()
                val release = AppUpdate.parseRelease(json)
                    ?: throw IOException("No se pudo leer la información de la última versión")
                prefs.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
                val newerThanInstalled = AppUpdate.isNewer(release.versionName, installedVersion)
                when {
                    previous is UpdateState.ReadyToInstall || previous is UpdateState.NeedsPermission -> {
                        val readyRelease = when (previous) {
                            is UpdateState.ReadyToInstall -> previous.release
                            is UpdateState.NeedsPermission -> previous.release
                            else -> release
                        }
                        if (newerThanInstalled && AppUpdate.isNewer(release.versionName, readyRelease.versionName)) {
                            prefs.edit().putString(KEY_AVAILABLE, AppUpdate.encodePersisted(release)).apply()
                            _state.value = UpdateState.Available(release)
                        } else {
                            // Conserva el APK ya preparado y su estado.
                            _state.value = previous
                        }
                    }
                    newerThanInstalled -> {
                        prefs.edit().putString(KEY_AVAILABLE, AppUpdate.encodePersisted(release)).apply()
                        _state.value = UpdateState.Available(release)
                    }
                    else -> {
                        prefs.edit().remove(KEY_AVAILABLE).apply()
                        _state.value = UpdateState.UpToDate(System.currentTimeMillis())
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // También en fallo se registra el intento para no martillear GitHub en cada reanudación.
                prefs.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
                val prevRelease = when (previous) {
                    is UpdateState.Available -> previous.release
                    is UpdateState.Failed -> previous.release
                    is UpdateState.ReadyToInstall -> previous.release
                    is UpdateState.NeedsPermission -> previous.release
                    else -> null
                }
                when {
                    previous is UpdateState.ReadyToInstall || previous is UpdateState.NeedsPermission -> {
                        _state.value = previous
                    }
                    !manual && previous is UpdateState.Available -> {
                        // Una falla de red no debe tapar una actualización ya detectada.
                        _state.value = previous
                    }
                    else -> {
                        _state.value = UpdateState.Failed(prevRelease, prettyError(e), manual)
                    }
                }
            }
        }
    }

    /** Recupera el último aviso de actualización para no ocultarlo entre arranques. */
    private fun restorePersistedState() {
        val raw = prefs.getString(KEY_AVAILABLE, null)
        if (raw.isNullOrBlank()) return
        val release = AppUpdate.decodePersisted(raw)
        if (release == null) {
            prefs.edit().remove(KEY_AVAILABLE).apply()
            return
        }
        if (!AppUpdate.isNewer(release.versionName, installedVersion)) {
            prefs.edit().remove(KEY_AVAILABLE).apply()
            return
        }
        val apk = apkFileFor(release)
        val ready = apk.exists() && runCatching {
            if (!looksLikeApk(apk)) throw IOException("APK inválido")
            validateApkPackage(apk)
            true
        }.getOrDefault(false)
        if (ready) {
            _state.value = UpdateState.ReadyToInstall(release, apk.absolutePath)
        } else {
            if (apk.exists()) runCatching { apk.delete() }
            _state.value = UpdateState.Available(release)
        }
    }

    /** Oculta el aviso de Inicio para esta versión (en Ajustes sigue apareciendo). */
    fun dismissAvailable() {
        val release = (_state.value as? UpdateState.Available)?.release ?: return
        _skippedVersion.value = release.versionName
        prefs.edit().putString(KEY_SKIPPED, release.versionName).apply()
    }

    /**
     * Acción principal del botón "Actualizar":
     * - si hay una versión nueva, la descarga y abre el instalador;
     * - si ya se descargó, abre el instalador (o pide el permiso que falte).
     */
    fun startUpdate() {
        when (val s = _state.value) {
            is UpdateState.Available -> download(s.release)
            is UpdateState.Failed -> s.release?.let { download(it) }
            is UpdateState.ReadyToInstall -> installApk(s.release, File(s.apkPath))
            is UpdateState.NeedsPermission -> installApk(s.release, File(s.apkPath))
            else -> Unit
        }
    }

    private suspend fun fetchLatestJson(): String {
        val request = Request.Builder()
            .url(AppUpdate.LATEST_API)
            .header("User-Agent", DEFAULT_USER_AGENT)
            .header("Accept", "application/vnd.github+json")
            .build()
        return checkClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException(
                    UpdateRules.githubHttpError(
                        resp.code,
                        resp.header("X-RateLimit-Remaining"),
                        resp.header("Retry-After")
                    )
                )
            }
            resp.body?.string()?.takeIf { it.isNotBlank() } ?: throw IOException("Respuesta vacía de GitHub")
        }
    }

    private fun download(release: AppRelease) {
        if (downloadJob?.isActive == true) return
        prefs.edit().putString(KEY_AVAILABLE, AppUpdate.encodePersisted(release)).apply()
        downloadJob = scope.launch {
            val dir = updatesDir()
            val target = apkFileFor(release)
            val tmp = File(dir, target.name + ".part")
            // Limpia APKs de versiones anteriores (o restos de descargas fallidas).
            runCatching {
                dir.listFiles()?.forEach { f -> if (f.absolutePath != target.absolutePath && f.name != tmp.name) f.delete() }
            }
            runCatching { tmp.delete() }
            _state.value = UpdateState.Downloading(release, 0L, release.apkSize)
            try {
                if (!UpdateRules.isSecureUrl(release.apkUrl)) {
                    throw IOException("La dirección de descarga no es segura")
                }
                if (UpdateRules.exceedsMaxApkSize(release.apkSize)) {
                    throw IOException("El APK de la actualización es demasiado grande")
                }
                val request = Request.Builder()
                    .url(release.apkUrl)
                    .header("User-Agent", DEFAULT_USER_AGENT)
                    .header("Accept", "application/octet-stream")
                    .build()
                downloadClient.newCall(request).execute().use { resp ->
                    if (!resp.request.url.isHttps) {
                        throw IOException("La descarga no es HTTPS")
                    }
                    if (!resp.isSuccessful) throw IOException("El servidor respondió HTTP ${resp.code}")
                    val body = resp.body ?: throw IOException("Respuesta vacía del servidor")
                    val contentLength = body.contentLength()
                    if (UpdateRules.exceedsMaxApkSize(contentLength)) {
                        throw IOException("El APK de la actualización es demasiado grande")
                    }
                    val total = contentLength.takeIf { it > 0L } ?: release.apkSize
                    var done = 0L
                    var lastEmit = 0L
                    body.byteStream().use { input ->
                        tmp.outputStream().use { out ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                if (done + n > MAX_APK_BYTES) {
                                    throw IOException("El APK de la actualización es demasiado grande")
                                }
                                out.write(buffer, 0, n)
                                done += n
                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 200L) {
                                    lastEmit = now
                                    _state.value = UpdateState.Downloading(release, done, total)
                                }
                            }
                        }
                    }
                    if (done < MIN_APK_BYTES) throw IOException("El archivo descargado es demasiado pequeño")
                    if (total > 0L && done != total) throw IOException("La descarga quedó incompleta")
                }
                if (!looksLikeApk(tmp)) throw IOException("El archivo descargado no es un APK válido")
                validateApkPackage(tmp)
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                _state.value = UpdateState.ReadyToInstall(release, target.absolutePath)
                installApk(release, target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                runCatching { tmp.delete() }
                _state.value = UpdateState.Failed(release, prettyError(e), manual = true)
            }
        }
    }

    private fun updatesDir(): File = File(appContext.filesDir, UPDATE_DIR).apply { mkdirs() }

    private fun apkFileFor(release: AppRelease): File {
        val safeVersion = release.versionName.replace(NON_SAFE_FILE_CHARS, "_")
        return File(updatesDir(), "lonco-iptv-$safeVersion.apk")
    }

    private fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || appContext.packageManager.canRequestPackageInstalls()

    private fun installApk(release: AppRelease, apk: File) {
        if (!apk.exists()) {
            _state.value = UpdateState.Failed(release, "El archivo de instalación ya no está disponible", manual = true)
            return
        }
        if (!canInstallPackages()) {
            _state.value = UpdateState.NeedsPermission(release, apk.absolutePath)
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            mainHandler.post {
                runCatching { appContext.startActivity(intent) }.onFailure {
                    _state.value = UpdateState.Failed(release, "No se pudo abrir el permiso de instalación", manual = true)
                }
            }
            return
        }
        val uri = runCatching {
            FileProvider.getUriForFile(appContext, "${appContext.packageName}.updates", apk)
        }.getOrElse {
            _state.value = UpdateState.Failed(release, "No se pudo preparar el archivo para instalar", manual = true)
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            // Algunos fabricantes de Android TV exigen clipData para conceder la URI al instalador.
            clipData = android.content.ClipData.newRawUri("apk", uri)
        }
        // Deja el estado como "listo para instalar" antes de abrir el instalador para no reabrirlo
        // en bucle cuando se vuelve a la app (p. ej. tras conceder el permiso de fuentes desconocidas).
        _state.value = UpdateState.ReadyToInstall(release, apk.absolutePath)
        mainHandler.post {
            runCatching { appContext.startActivity(intent) }.onFailure {
                _state.value = UpdateState.Failed(release, "No se pudo abrir el instalador de Android", manual = true)
            }
        }
    }

    /** Verifica que el APK descargado sea de este mismo paquete y del mismo firmante que la app. */
    @Suppress("DEPRECATION")
    private fun validateApkPackage(apk: File) {
        val pm = appContext.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val info = pm.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: throw IOException("El archivo descargado no es un APK válido")
        if (info.packageName != appContext.packageName) {
            throw IOException("El APK descargado no corresponde a esta aplicación")
        }
        val installedCerts = runCatching { signerCerts(pm.getPackageInfo(appContext.packageName, flags)) }.getOrNull().orEmpty()
        val archiveCerts = signerCerts(info)
        if (installedCerts.isNotEmpty() && !sameSigner(installedCerts, archiveCerts)) {
            throw IOException("El APK descargado no tiene la misma firma que la app instalada")
        }
    }

    /** Certificados del firmante (API 28+ con GET_SIGNING_CERTIFICATES; antes con GET_SIGNATURES). */
    @Suppress("DEPRECATION")
    private fun signerCerts(info: PackageInfo): List<ByteArray> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signers = info.signingInfo?.apkContentsSigners
            if (!signers.isNullOrEmpty()) return signers.map { it.toByteArray() }
        }
        return info.signatures?.map { it.toByteArray() } ?: emptyList()
    }

    private fun sameSigner(a: List<ByteArray>, b: List<ByteArray>): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        return a.all { ca -> b.any { cb -> ca.contentEquals(cb) } } &&
            b.all { cb -> a.any { ca -> ca.contentEquals(cb) } }
    }

    /** Un APK es un ZIP: debe empezar con "PK" y pesar algo razonable. */
    private fun looksLikeApk(file: File): Boolean {
        if (!file.exists() || file.length() < MIN_APK_BYTES) return false
        return runCatching {
            file.inputStream().use { input ->
                val b0 = input.read()
                val b1 = input.read()
                b0 == 'P'.code && b1 == 'K'.code
            }
        }.getOrDefault(false)
    }

    private fun prettyError(e: Exception): String = when (e) {
        is UnknownHostException -> "Sin conexión a internet"
        is SocketTimeoutException -> "La conexión tardó demasiado"
        else -> e.message?.take(140) ?: "No se pudo completar la actualización"
    }

    companion object {
        private const val UPDATE_DIR = "updates"
        private const val APK_MIME = "application/vnd.android.package-archive"
        private const val MIN_APK_BYTES = 100_000L
        private const val MAX_APK_BYTES = UpdateRules.MAX_APK_BYTES
        private const val STALE_MS = 6 * 3_600_000L
        private const val KEY_LAST_CHECK = "update_last_check"
        private const val KEY_SKIPPED = "update_skipped_version"
        private const val KEY_AUTO = "update_auto"
        private const val KEY_AVAILABLE = "update_available_json"
        private val NON_SAFE_FILE_CHARS = Regex("[^0-9A-Za-z._-]")
    }
}
