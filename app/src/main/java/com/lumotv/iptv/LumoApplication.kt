package com.lumotv.iptv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.lumotv.iptv.data.CatalogRepository
import com.lumotv.iptv.data.PlaylistStore
import com.lumotv.iptv.data.model.DEFAULT_USER_AGENT
import okhttp3.OkHttpClient

class LumoApplication : Application(), ImageLoaderFactory {
    val repository: CatalogRepository by lazy { CatalogRepository(this, PlaylistStore(this)) }

    override fun onCreate() {
        super.onCreate()
        repository.start()
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient {
            OkHttpClient.Builder().addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder().header("User-Agent", DEFAULT_USER_AGENT).build())
            }.build()
        }
        .crossfade(true)
        .build()
}