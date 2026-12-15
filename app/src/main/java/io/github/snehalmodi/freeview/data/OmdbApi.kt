package io.github.snehalmodi.freeview.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** Films that came from OMDb. Their id is the number in the IMDb id, so tt0073707 is 73707. */
const val OMDB_MOVIE = "omdb"

data class Rating(val source: String, val value: String)

class OmdbApi(
    private val key: () -> String,
    private val client: OkHttpClient,
    private val baseUrl: String = "https://www.omdbapi.com/",
) {
    suspend fun search(query: String, page: Int): Page {
        val found = get<Search>("s" to query, "type" to "movie", "page" to "$page")
        // OMDb answers "False" both for no matches and for very short searches.
        val films = found.films.mapNotNull { film ->
            val id = imdbNumber(film.imdbId) ?: return@mapNotNull null
            Title(id, title = film.title, posterPath = known(film.poster), releaseDate = film.year, mediaType = OMDB_MOVIE)
        }
        val total = found.totalResults?.toIntOrNull() ?: 0
        return Page(page = page, totalPages = (total + PAGE_SIZE - 1) / PAGE_SIZE, results = films)
    }

    suspend fun details(id: Int): Details {
        val film = film(imdbId(id))
        if (film.response != "True") throw ApiException("OMDb has no page for this title.")
        return Details(
            id = id,
            title = film.title,
            overview = known(film.plot).orEmpty(),
            posterPath = known(film.poster),
            backdropPath = known(film.poster),
            voteAverage = film.imdbRating?.toDoubleOrNull() ?: 0.0,
            releaseDate = film.year,
            runtime = film.runtime?.substringBefore(" ")?.toIntOrNull(),
            genres = names(film.genre).mapIndexed { index, name -> Genre(index, name) },
            credits = Credits(names(film.actors).map { CastMember(name = it) }),
            externalIds = ExternalIds(imdbId(id)),
            source = Source("OMDb", "https://www.imdb.com/title/${imdbId(id)}/", "Open on IMDb"),
        )
    }

    suspend fun ratings(imdbId: String): List<Rating> =
        film(imdbId).ratings.map { Rating(if (it.source == "Internet Movie Database") "IMDb" else it.source, it.value) }

    private suspend fun film(imdbId: String): Film = get("i" to imdbId, "plot" to "full")

    private suspend inline fun <reified T> get(vararg params: Pair<String, String>): T {
        val key = key()
        if (key.isEmpty()) throw ApiException("Add an OMDb key to search films when TMDB cannot be reached.")
        val url = baseUrl.toHttpUrl().newBuilder().addQueryParameter("apikey", key)
        params.forEach { (name, value) -> url.addQueryParameter(name, value) }
        return client.getJson("OMDb", url.build())
    }

    /** OMDb writes "N/A" for anything it does not know. */
    private fun known(text: String?): String? = text?.takeIf { it.isNotBlank() && it != "N/A" }
    private fun names(text: String?): List<String> = known(text)?.split(", ").orEmpty()

    private fun imdbNumber(imdbId: String): Int? = imdbId.removePrefix("tt").toIntOrNull()
    private fun imdbId(number: Int): String = "tt" + number.toString().padStart(7, '0')

    @Serializable
    private class Search(
        @SerialName("Search") val films: List<Found> = emptyList(),
        val totalResults: String? = null,
    )

    @Serializable
    private class Found(
        @SerialName("Title") val title: String = "",
        @SerialName("Year") val year: String? = null,
        @SerialName("imdbID") val imdbId: String = "",
        @SerialName("Poster") val poster: String? = null,
    )

    @Serializable
    private class Film(
        @SerialName("Response") val response: String = "False",
        @SerialName("Title") val title: String = "",
        @SerialName("Year") val year: String? = null,
        @SerialName("Runtime") val runtime: String? = null,
        @SerialName("Genre") val genre: String? = null,
        @SerialName("Actors") val actors: String? = null,
        @SerialName("Plot") val plot: String? = null,
        @SerialName("Poster") val poster: String? = null,
        val imdbRating: String? = null,
        @SerialName("Ratings") val ratings: List<Score> = emptyList(),
    )

    @Serializable
    private class Score(@SerialName("Source") val source: String = "", @SerialName("Value") val value: String = "")

    private companion object {
        const val PAGE_SIZE = 10
    }
}
