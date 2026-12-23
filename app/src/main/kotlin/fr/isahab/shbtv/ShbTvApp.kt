package fr.isahab.shbtv

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.allowRgb565

class ShbTvApp : Application(), SingletonImageLoader.Factory {

    /** Affiches : peu de mémoire (télés à 1 Go), le reste sur le disque. */
    override fun newImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .memoryCache { MemoryCache.Builder().maxSizeBytes(24L * 1024 * 1024).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("affiches"))
                    .maxSizeBytes(80L * 1024 * 1024)
                    .build()
            }
            .allowRgb565(true)
            .build()
}
