package com.lumotv.iptv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.lumotv.iptv.data.CatalogRepository
import com.lumotv.iptv.data.PlaylistStore
import com.lumotv.iptv.data.model.DEFAULT_USER_AGENT
import com.lumotv.iptv.data.update.UpdateManager
import okhttp3.OkHttpClient

class LumoApplication : Application(), ImageLoaderFactory {
    val repository: CatalogRepository by lazy { CatalogRepository(this, PlaylistStore(this)) }
    val updates: UpdateManager by lazy { UpdateManager(this) }

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        repository.start()
        updates.attach(this)
        updates.checkIfStale()
    }

    override fun newImageLoader(): ImageLoader {
        val ctx = applicationContext
        return ImageLoader.Builder(ctx)
            .okHttpClient {
                OkHttpClient.Builder().addInterceptor { chain ->
                    chain.proceed(chain.request().newBuilder().header("User-Agent", DEFAULT_USER_AGENT).build())
                }.build()
            }
            // En cuentas grandes hay miles de logos: limitamos la caché para no llenar el heap del TV.
            .memoryCache {
                MemoryCache.Builder(ctx)
                    .maxSizePercent(0.12)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(64L * 1024 * 1024)
                    .build()
            }
            .crossfade(false)
            .build()
    }
}
