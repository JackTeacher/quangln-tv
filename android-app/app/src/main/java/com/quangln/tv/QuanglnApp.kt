package com.quangln.tv

import android.app.Application
import android.content.Context
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class QuanglnApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val trace = Log.getStackTraceString(throwable)
                File(filesDir, CRASH_FILE_NAME).writeText(
                    "Thread: ${thread.name}\n$trace",
                    Charsets.UTF_8
                )
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    override fun newImageLoader(): ImageLoader {
        val logoClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "QUANGLN-TV/4.0 (https://github.com/quangln; AndroidTV) OkHttp/4.12"
                    )
                    .build()
                chain.proceed(req)
            }
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(logoClient)
            .components {
                add(SvgDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("channel_logos"))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }

    companion object {
        private const val CRASH_FILE_NAME = "last_crash.txt"

        fun readLastCrash(context: Context): String? {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            if (!file.exists() || file.length() == 0L) return null
            return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
        }

        fun clearLastCrash(context: Context) {
            runCatching { File(context.filesDir, CRASH_FILE_NAME).delete() }
        }
    }
}
