package io.github.snehalmodi.freeview.data

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

@OptIn(ExperimentalSerializationApi::class)
val AppJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    namingStrategy = JsonNamingStrategy.SnakeCase
}

const val MOVIE = "movie"
const val TV = "tv"

/** A film or series as it appears in lists. TMDB uses title/releaseDate for films and name/firstAirDate for series. */
@Serializable
data class Title(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val overview: String = "",
    val voteAverage: Double = 0.0,
    val releaseDate: String? = null,
    val firstAirDate: String? = null,
    val mediaType: String? = null,
) {
    val label get() = title ?: name ?: "Untitled"
    val year get() = yearOf(releaseDate ?: firstAirDate)
    val type get() = mediaType ?: if (title != null) MOVIE else TV
    val key get() = "$type-$id"
}

@Serializable
data class Page(
    val page: Int = 1,
    val totalPages: Int = 1,
    val results: List<Title> = emptyList(),
    /** True when TMDB could not be reached and the titles came from OMDb and TVmaze. */
    @Transient val fromBackup: Boolean = false,
)

@Serializable
data class Genre(val id: Int, val name: String)

@Serializable
data class GenreList(val genres: List<Genre> = emptyList())

@Serializable
data class Details(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    val tagline: String? = null,
    val overview: String = "",
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val voteAverage: Double = 0.0,
    val releaseDate: String? = null,
    val firstAirDate: String? = null,
    val runtime: Int? = null,
    val numberOfSeasons: Int? = null,
    val genres: List<Genre> = emptyList(),
    val seasons: List<Season> = emptyList(),
    val credits: Credits = Credits(),
    val videos: Videos = Videos(),
    val recommendations: Page = Page(),
    @SerialName("watch/providers") val watchProviders: WatchProviders = WatchProviders(),
    val externalIds: ExternalIds = ExternalIds(),
    /** Set when the details did not come from TMDB. */
    @Transient val source: Source? = null,
) {
    val label get() = title ?: name ?: "Untitled"
    val year get() = yearOf(releaseDate ?: firstAirDate)

    /** YouTube id of the best trailer: official trailers first, then any trailer, then a teaser. */
    val trailerId: String?
        get() = videos.results
            .filter { it.site == "YouTube" && it.type in listOf("Trailer", "Teaser") }
            .minByOrNull { (if (it.type == "Trailer") 0 else 2) + (if (it.official) 0 else 1) }
            ?.key

    fun toTitle(type: String) = Title(
        id = id, title = title, name = name, posterPath = posterPath, backdropPath = backdropPath,
        voteAverage = voteAverage, releaseDate = releaseDate, firstAirDate = firstAirDate, mediaType = type,
    )
}

@Serializable
data class ExternalIds(val imdbId: String? = null)

/** Who to credit for the details, and their page for this title. */
data class Source(val name: String, val url: String, val linkText: String)

@Serializable
data class Credits(val cast: List<CastMember> = emptyList())

@Serializable
data class CastMember(val name: String = "", val character: String? = null, val profilePath: String? = null)

@Serializable
data class Videos(val results: List<Video> = emptyList())

@Serializable
data class Video(val key: String = "", val site: String = "", val type: String = "", val official: Boolean = false)

@Serializable
data class WatchProviders(val results: Map<String, CountryProviders> = emptyMap())

@Serializable
data class CountryProviders(
    val link: String? = null,
    val flatrate: List<Provider> = emptyList(),
    val free: List<Provider> = emptyList(),
    val ads: List<Provider> = emptyList(),
    val rent: List<Provider> = emptyList(),
    val buy: List<Provider> = emptyList(),
) {
    val groups
        get() = listOf(
            "Stream" to flatrate, "Free" to free, "Free with ads" to ads, "Rent" to rent, "Buy" to buy,
        ).filter { it.second.isNotEmpty() }
}

@Serializable
data class Provider(val providerId: Int = 0, val providerName: String = "", val logoPath: String? = null)

@Serializable
data class Season(
    val seasonNumber: Int = 0,
    val name: String = "",
    val episodeCount: Int = 0,
    val airDate: String? = null,
    val posterPath: String? = null,
)

@Serializable
data class SeasonDetails(val name: String = "", val overview: String = "", val episodes: List<Episode> = emptyList())

@Serializable
data class Episode(
    val episodeNumber: Int = 0,
    val name: String = "",
    val overview: String = "",
    val airDate: String? = null,
    val runtime: Int? = null,
    val stillPath: String? = null,
)

fun yearOf(date: String?): String? = date?.take(4)?.takeIf { it.length == 4 }

/** size is one of TMDB's fixed widths, such as w342. Pictures from OMDb and TVmaze are already full addresses. */
fun imageUrl(path: String?, size: String): String? =
    path?.let { if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/$size$it" }
