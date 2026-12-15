package io.github.snehalmodi.freeview

import android.app.Application
import android.content.Context
import io.github.snehalmodi.freeview.data.Catalogue
import io.github.snehalmodi.freeview.data.KeyStore
import io.github.snehalmodi.freeview.data.OmdbApi
import io.github.snehalmodi.freeview.data.Playback
import io.github.snehalmodi.freeview.data.TmdbApi
import io.github.snehalmodi.freeview.data.TvMazeApi
import io.github.snehalmodi.freeview.data.Watchlist
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class FreeViewApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
    }
}

/** The few objects the whole app shares. */
object Graph {
    lateinit var tmdbKey: KeyStore
        private set
    lateinit var omdbKey: KeyStore
        private set
    lateinit var watchlist: Watchlist
        private set
    lateinit var playback: Playback
        private set
    lateinit var tmdb: TmdbApi
        private set
    lateinit var catalogue: Catalogue
        private set

    fun init(context: Context) {
        val prefs = context.getSharedPreferences("freeview", Context.MODE_PRIVATE)
        tmdbKey = KeyStore(prefs, "tmdb_key", BuildConfig.TMDB_KEY)
        omdbKey = KeyStore(prefs, "omdb_key", BuildConfig.OMDB_KEY)
        watchlist = Watchlist(prefs)
        playback = Playback(prefs)
        val client = OkHttpClient.Builder()
            .cache(Cache(File(context.cacheDir, "tmdb"), 20L * 1024 * 1024))
            .connectTimeout(6, TimeUnit.SECONDS) // A blocked TMDB should not hold up the backup for long.
            .build()
        val testServer = BuildConfig.TMDB_BASE_URL
        tmdb = TmdbApi(
            baseUrls = if (testServer.isEmpty()) TmdbApi.OFFICIAL_URLS else listOf(testServer),
            key = { tmdbKey.key.value },
            client = client,
        )
        catalogue = Catalogue(tmdb, OmdbApi({ omdbKey.key.value }, client), TvMazeApi(client))
    }
}
