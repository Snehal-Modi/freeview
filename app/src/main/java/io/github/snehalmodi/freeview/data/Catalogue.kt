package io.github.snehalmodi.freeview.data

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class HomeData(
    val trending: List<Title>,
    val rows: List<Pair<String, List<Title>>>,
    val movieGenres: List<Genre> = emptyList(),
    val tvGenres: List<Genre> = emptyList(),
    /** True when TMDB could not be used and the series came from TVmaze. */
    val fromBackup: Boolean = false,
)

/**
 * The home page, search, details and seasons from whichever service can answer.
 * TMDB is used first. Without it (no key, or it cannot be reached), films come from OMDb and series from TVmaze,
 * so the app always opens with something to look at.
 */
class Catalogue(
    private val tmdb: TmdbApi,
    private val omdb: OmdbApi,
    private val tvMaze: TvMazeApi,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private var skipTmdbUntil = 0L

    suspend fun home(): HomeData =
        try {
            tmdbHome()
        } catch (tmdbError: ApiException) {
            val rows = runCatchingApi { tvMaze.popular() }.getOrElse { throw tmdbError }
            HomeData(trending = rows.first().second, rows = rows.drop(1), fromBackup = true)
        }

    private suspend fun tmdbHome(): HomeData = coroutineScope {
        val trending = async { tmdb.trending().results.filter { it.type == MOVIE || it.type == TV } }
        val rows = listOf(
            "Popular films" to async { tmdb.popular(MOVIE) },
            "Popular series" to async { tmdb.popular(TV) },
            "Films from ${tmdb.regionName}" to async { tmdb.madeInRegion(MOVIE) },
            "Series from ${tmdb.regionName}" to async { tmdb.madeInRegion(TV) },
            "Top rated films" to async { tmdb.topRated(MOVIE) },
            "Top rated series" to async { tmdb.topRated(TV) },
        )
        val movieGenres = async { tmdb.genres(MOVIE) }
        val tvGenres = async { tmdb.genres(TV) }
        HomeData(
            trending = trending.await(),
            rows = rows.map { (name, page) -> name to page.await().results },
            movieGenres = movieGenres.await(),
            tvGenres = tvGenres.await(),
        )
    }

    suspend fun search(query: String, page: Int): Page {
        if (now() >= skipTmdbUntil) {
            try {
                return tmdb.search(query, page)
            } catch (e: ApiException) {
                if (!e.unreachable && !e.badKey) throw e
                // Do not make every new search wait for TMDB to fail again.
                if (e.unreachable) skipTmdbUntil = now() + SKIP_MILLIS
            }
        }
        return backupSearch(query, page)
    }

    private suspend fun backupSearch(query: String, page: Int): Page = coroutineScope {
        val series = async { runCatchingApi { if (page == 1) tvMaze.search(query) else emptyList() } }
        val films = async { runCatchingApi { omdb.search(query, page) } }
        val foundSeries = series.await()
        val foundFilms = films.await()
        // One of the two is enough. Only fail when neither answered.
        if (foundSeries.isFailure && foundFilms.isFailure) throw foundFilms.exceptionOrNull()!!
        val filmPage = foundFilms.getOrDefault(Page())
        Page(
            page = page,
            totalPages = filmPage.totalPages,
            // TVmaze also returns names that are only a little similar, so real matches from both go first.
            results = (foundSeries.getOrDefault(emptyList()) + filmPage.results)
                .sortedByDescending { it.label.contains(query, ignoreCase = true) },
            fromBackup = true,
        )
    }

    suspend fun details(type: String, id: Int): Details = when (type) {
        OMDB_MOVIE -> omdb.details(id)
        TVMAZE_TV -> tvMaze.details(id)
        else -> tmdb.details(type, id)
    }

    suspend fun season(type: String, seriesId: Int, number: Int): SeasonDetails =
        if (type == TVMAZE_TV) tvMaze.season(seriesId, number) else tmdb.season(seriesId, number)

    /** IMDb, Rotten Tomatoes and Metacritic scores. They are an extra, so any problem just means an empty list. */
    suspend fun ratings(imdbId: String?): List<Rating> =
        if (imdbId.isNullOrEmpty()) emptyList() else runCatchingApi { omdb.ratings(imdbId) }.getOrDefault(emptyList())

    /** Like runCatching, but lets everything except API errors through, so cancelling still works. */
    private inline fun <T> runCatchingApi(block: () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: ApiException) {
            Result.failure(e)
        }

    private companion object {
        const val SKIP_MILLIS = 2 * 60 * 1000L
    }
}
