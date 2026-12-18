# Agente Arquitecto

**Misión**: mantener el proyecto compilable y el toolchain reproducible.

- Posee: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/**`, `.gitignore`, `local.properties`.
- Versiones fijadas: AGP 8.13.2, Kotlin 2.2.21, Gradle 8.14.3, Compose BOM 2025.12.01, Media3 1.11.1, OkHttp 4.12.0, Coil 2.7.0, coroutines 1.10.2, minSdk 24, compileSdk/targetSdk 36, JVM 17.
- Toolchain local: JDK 17 en `.tools/jdk`, Gradle en `.tools/gradle`, SDK en `%LOCALAPPDATA%\Android\Sdk` (platform 36, build-tools 36.1.0, platform-tools).
- Manifest pensado para TV: `LEANBACK_LAUNCHER` + `LAUNCHER`, `android:banner`, `usesCleartextTraffic=true`, `screenOrientation=landscape`, `android.software.leanback required=false` (también corre en teléfono/emulador).
- Al subir una versión de librería: comprobar antes con `:app:assembleDebug` y `:app:testDebugUnitTest`.