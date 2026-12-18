# Agente Arquitecto

**Misión**: mantener el proyecto compilable, el toolchain reproducible y la presentación legal del repo (Chanta IPTV = solo reproductor IPTV).

- Posee: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/**`, `.gitignore`, `local.properties`, `README.md`, `AGENTS.md`, `docs/PLAN.md`, `agents/`.
- Versiones fijadas: AGP 8.13.2, Kotlin 2.2.21, Gradle 8.14.3, Compose BOM 2025.12.01, Media3 1.11.1 (ExoPlayer, no VLC), OkHttp 4.12.0, Coil 2.7.0, coroutines 1.10.2, minSdk 24, compileSdk/targetSdk 36, JVM 17.
- Versión actual: **1.3.0** (`versionCode = 5`), renombre a **Chanta IPTV** con logo lonco mapuche, autoactualización desde GitHub, mejoras de UI y reproductor. Release: `https://github.com/peputogamer2/lumo-tv/releases/download/v1.3.0/chanta-iptv.apk`. El paquete `com.lumotv.iptv`, el repo de GitHub `peputogamer2/lumo-tv` y las preferencias `lumo_prefs` se mantienen para actualizar desde v1.2.1 sin perder datos.
- Toolchain local: JDK 17 en `.tools/jdk`, Gradle en `.tools/gradle`, SDK en `%LOCALAPPDATA%\Android\Sdk` (platform 36, build-tools 36.1.0, platform-tools).
- Manifest pensado para TV: `LEANBACK_LAUNCHER` + `LAUNCHER`, `android:banner`, `android:largeHeap="true"`, `usesCleartextTraffic=true`, `screenOrientation=landscape`, `android.software.leanback required=false` (también corre en teléfono/emulador).
- Al subir versión: `versionCode`/`versionName` en `app/build.gradle.kts`, `ReleaseNotes.CURRENT_VERSION` (UI), README (URL de release + novedades), `docs/PLAN.md` y `AGENTS.md`.
- **Nota legal**: README/docs presentan Chanta IPTV como reproductor IPTV para Android TV/Google TV que no incluye ni vende listas ni contenido; solo listas públicas y legales (iptv-org Chile, iptv-org Español, Free-TV/IPTV); nunca credenciales ni fuentes no verificadas.
- **Autoactualización (v1.3.0)**: `UpdateManager` + `AppUpdate` consultan GitHub Releases, comparan versión, descargan el APK por HTTPS y abren el instalador con FileProvider (`res/xml/update_paths.xml`, permiso `REQUEST_INSTALL_PACKAGES`). El asset de cada release debe llamarse `chanta-iptv.apk` (o `app-release.apk`) y firmarse con la misma clave; el renombre de la app no cambia `applicationId`.
- **Recursos de tema**: `Theme.Chanta`, colores `chanta_*`, ícono `ic_launcher.xml` y banner `banner.xml` con el lonco mapuche; `app_name` = "Chanta IPTV".
- Al subir una versión de librería: comprobar antes con `:app:assembleDebug` y `:app:testDebugUnitTest`. No declarar resultados de tests/build sin ejecutarlos.
