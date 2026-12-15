package io.github.snehalmodi.freeview.data

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Search, details and seasons from whichever service can answer.
 * TMDB is used first. When it cannot be reached, films come from OMDb and series from TVmaze.
 */
class Catalogue(
    private val tmdb: TmdbApi,
    private val omdb: OmdbApi,
    private val tvMaze: TvMazeApi,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private var skipTmdbUntil = 0L

    suspend fun search(query: String, page: Int): Page {
        if (now() >= skipTmdbUntil) {
            try {
                return tmdb.search(query, page)
            } catch (e: ApiException) {
                if (!e.unreachable) throw e
                // Do not make every new search wait for TMDB to fail again.
                skipTmdbUntil = now() + SKIP_MILLIS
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
