package io.github.snehalmodi.freeview.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** Series that came from TVmaze, with TVmaze's own id. */
const val TVMAZE_TV = "tvmaze"

/** TVmaze needs no key. Its licence asks apps to credit it and link back. */
class TvMazeApi(private val client: OkHttpClient, private val baseUrl: String = "https://api.tvmaze.com/") {

    suspend fun search(query: String): List<Title> =
        get<List<Found>>("search/shows", "q" to query).map { (show) -> title(show) }

    /** Well-known series, split into rows for the home page. The first row is the most popular ones. */
    suspend fun popular(): List<Pair<String, List<Title>>> {
        val shows = get<List<Show>>("shows", "page" to "0").filter { it.image != null }.sortedByDescending { it.weight }
        val genres = listOf("Comedy", "Crime", "Science-Fiction", "Drama", "Thriller", "Anime")
        val rows = listOf("Popular series" to shows, "Top rated series" to shows.sortedByDescending { it.rating.average ?: 0.0 }) +
            genres.map { genre -> "$genre series" to shows.filter { genre in it.genres } }
        return rows.map { (name, list) -> name to list.take(ROW_SIZE).map(::title) }
    }

    private fun title(show: Show) = Title(
        id = show.id,
        name = show.name,
        posterPath = show.image?.medium,
        backdropPath = show.image?.original,
        overview = plainText(show.summary),
        voteAverage = show.rating.average ?: 0.0,
        firstAirDate = show.premiered,
        mediaType = TVMAZE_TV,
    )

    suspend fun details(id: Int): Details {
        val show = get<Show>("shows/$id", "embed[]" to "cast", "embed[]" to "seasons")
        return Details(
            id = id,
            name = show.name,
            overview = plainText(show.summary),
            posterPath = show.image?.medium,
            backdropPath = show.image?.original,
            voteAverage = show.rating.average ?: 0.0,
            firstAirDate = show.premiered,
            numberOfSeasons = show.embedded.seasons.size.takeIf { it > 0 },
            genres = show.genres.mapIndexed { index, name -> Genre(index, name) },
            seasons = show.embedded.seasons.map {
                Season(it.number, it.name.ifEmpty { "Season ${it.number}" }, it.episodeOrder ?: 0, it.premiereDate, it.image?.medium)
            },
            credits = Credits(show.embedded.cast.map { CastMember(it.person.name, it.character.name, it.person.image?.medium) }),
            externalIds = ExternalIds(show.externals.imdb),
            source = Source("TVmaze", show.url, "Open on TVmaze"),
        )
    }

    suspend fun season(showId: Int, number: Int): SeasonDetails {
        val episodes = get<List<ShowEpisode>>("shows/$showId/episodes").filter { it.season == number }
        return SeasonDetails(
            episodes = episodes.map {
                Episode(it.number ?: 0, it.name, plainText(it.summary), it.airdate, it.runtime, it.image?.medium)
            },
        )
    }

    private suspend inline fun <reified T> get(path: String, vararg params: Pair<String, String>): T {
        val url = baseUrl.toHttpUrl().newBuilder().addPathSegments(path)
        params.forEach { (name, value) -> url.addQueryParameter(name, value) }
        return client.getJson("TVmaze", url.build())
    }

    @Serializable
    private data class Found(val show: Show)

    @Serializable
    private class Show(
        val id: Int,
        val url: String = "https://www.tvmaze.com",
        val name: String = "",
        val genres: List<String> = emptyList(),
        val premiered: String? = null,
        val rating: Average = Average(),
        val image: Image? = null,
        val summary: String? = null,
        /** How popular TVmaze says the series is, from 0 to 100. */
        val weight: Int = 0,
        val externals: Externals = Externals(),
        @SerialName("_embedded") val embedded: Embedded = Embedded(),
    )

    @Serializable
    private class Average(val average: Double? = null)

    @Serializable
    private class Image(val medium: String? = null, val original: String? = null)

    @Serializable
    private class Externals(val imdb: String? = null)

    @Serializable
    private class Embedded(val cast: List<Role> = emptyList(), val seasons: List<ShowSeason> = emptyList())

    @Serializable
    private class Role(val person: Named = Named(), val character: Named = Named())

    @Serializable
    private class Named(val name: String = "", val image: Image? = null)

    @Serializable
    private class ShowSeason(
        val number: Int = 0,
        val name: String = "",
        val episodeOrder: Int? = null,
        val premiereDate: String? = null,
        val image: Image? = null,
    )

    @Serializable
    private class ShowEpisode(
        val season: Int = 0,
        val number: Int? = null,
        val name: String = "",
        val airdate: String? = null,
        val runtime: Int? = null,
        val image: Image? = null,
        val summary: String? = null,
    )

    private companion object {
        const val ROW_SIZE = 20
    }
}

/** TVmaze descriptions are small pieces of HTML. */
internal fun plainText(html: String?): String = html.orEmpty()
    .replace(Regex("</p>\\s*<p>|<br\\s*/?>"), "\n")
    .replace(Regex("<[^>]+>"), "")
    .replace("&nbsp;", " ")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&amp;", "&")
    .trim()
