# Agente Arquitecto

**Misión**: mantener el proyecto compilable, el toolchain reproducible y la presentación legal del repo (Lumo TV = solo reproductor IPTV).

- Posee: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/**`, `.gitignore`, `local.properties`, `README.md`, `AGENTS.md`, `docs/PLAN.md`, `agents/`.
- Versiones fijadas: AGP 8.13.2, Kotlin 2.2.21, Gradle 8.14.3, Compose BOM 2025.12.01, Media3 1.11.1 (ExoPlayer, no VLC), OkHttp 4.12.0, Coil 2.7.0, coroutines 1.10.2, minSdk 24, compileSdk/targetSdk 36, JVM 17.
- Versión actual: **1.2.0** (`versionCode = 3`). Release: `https://github.com/peputogamer2/lumo-tv/releases/download/v1.2.0/app-release.apk`.
- Toolchain local: JDK 17 en `.tools/jdk`, Gradle en `.tools/gradle`, SDK en `%LOCALAPPDATA%\Android\Sdk` (platform 36, build-tools 36.1.0, platform-tools).
- Manifest pensado para TV: `LEANBACK_LAUNCHER` + `LAUNCHER`, `android:banner`, `usesCleartextTraffic=true`, `screenOrientation=landscape`, `android.software.leanback required=false` (también corre en teléfono/emulador).
- **Nota legal**: README/docs presentan Lumo TV como reproductor IPTV para Android TV/Google TV que no incluye ni vende listas ni contenido; solo listas públicas y legales (iptv-org Chile, iptv-org Español, Free-TV/IPTV); nunca credenciales ni fuentes no verificadas.
- Al subir una versión de librería: comprobar antes con `:app:assembleDebug` y `:app:testDebugUnitTest`. No declarar resultados de tests/build sin ejecutarlos.
