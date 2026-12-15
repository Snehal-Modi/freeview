package io.github.snehalmodi.freeview.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.snehalmodi.freeview.Graph
import io.github.snehalmodi.freeview.R
import io.github.snehalmodi.freeview.data.CastMember
import io.github.snehalmodi.freeview.data.CountryProviders
import io.github.snehalmodi.freeview.data.Details
import io.github.snehalmodi.freeview.data.Episode
import io.github.snehalmodi.freeview.data.MOVIE
import io.github.snehalmodi.freeview.data.Rating
import io.github.snehalmodi.freeview.data.Season
import io.github.snehalmodi.freeview.data.Source
import io.github.snehalmodi.freeview.data.Title
import io.github.snehalmodi.freeview.data.freeFilm
import io.github.snehalmodi.freeview.data.imageUrl
import io.github.snehalmodi.freeview.data.yearOf

@Composable
fun DetailScreen(
    type: String,
    id: Int,
    onBack: () -> Unit,
    onOpen: (Title) -> Unit,
    onTrailer: (String) -> Unit,
    onPlayFree: (Int) -> Unit,
    onSeason: (Season) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Load("detail", { Graph.catalogue.details(type, id) }) { details ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
                item { Header(details) }
                item { Actions(type, details, onTrailer, onPlayFree) }
                item {
                    Text(
                        details.overview.ifEmpty { "No description yet." },
                        Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                item { Ratings(details.externalIds.imdbId) }
                item {
                    val source = details.source
                    if (source == null) WhereToWatch(Graph.tmdb.providersFor(details)) else SourceCredit(source)
                }
                if (details.seasons.isNotEmpty()) {
                    item { SectionTitle("Seasons") }
                    items(details.seasons) { SeasonRow(it) { onSeason(it) } }
                }
                item { Cast(details.credits.cast.take(20)) }
                item { PosterRow("More like this", details.recommendations.results, onOpen) }
            }
        }
        IconAction(
            R.drawable.ic_back,
            "Back",
            onBack,
            Modifier
                .statusBarsPadding()
                .padding(8.dp)
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.6f), CircleShape),
        )
    }
}

@Composable
private fun Header(details: Details) {
    Box(Modifier.fillMaxWidth().height(340.dp).background(MaterialTheme.colorScheme.surfaceVariant)) {
        Backdrop(details.backdropPath)
        Column(
            Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                details.label,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    details.year,
                    details.runtime?.takeIf { it > 0 }?.let(::duration),
                    details.numberOfSeasons?.let { if (it == 1) "1 season" else "$it seasons" },
                    rating(details.voteAverage),
                ).joinToString("  "),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                details.genres.joinToString(", ") { it.name },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private fun duration(minutes: Int) = if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"

@Composable
private fun Actions(type: String, details: Details, onTrailer: (String) -> Unit, onPlayFree: (Int) -> Unit) {
    val watchlist by Graph.watchlist.items.collectAsState()
    val title = details.toTitle(type)
    val saved = watchlist.any { it.key == title.key }
    val trailer = details.trailerId
    val free = if (type == MOVIE) freeFilm(details.id) else null

    FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (free != null) Button({ onPlayFree(free.tmdbId) }) { ButtonContent(R.drawable.ic_play, "Watch free") }
        if (trailer != null) FilledTonalButton({ onTrailer(trailer) }) { ButtonContent(R.drawable.ic_play, "Trailer") }
        OutlinedButton({ Graph.watchlist.toggle(title) }) {
            ButtonContent(
                if (saved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
                if (saved) "In watchlist" else "Add to watchlist",
            )
        }
    }
}

@Composable
private fun ButtonContent(icon: Int, text: String) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
    Text(text)
}

/** Scores from OMDb. They load after the page, and nothing shows if there are none. */
@Composable
private fun Ratings(imdbId: String?) {
    val ratings by produceState(emptyList<Rating>(), imdbId) { value = Graph.catalogue.ratings(imdbId) }
    if (ratings.isEmpty()) return
    Column {
        SectionTitle("Ratings")
        FlowRow(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ratings.forEach { rating ->
                Column {
                    Text(rating.value, style = MaterialTheme.typography.titleLarge)
                    Text(
                        rating.source,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceCredit(source: Source) {
    val context = LocalContext.current
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
        Text(
            "These details are from ${source.name}, not TMDB, so there is no trailer or where-to-watch list.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedButton({ context.openLink(source.url) }, Modifier.padding(top = 8.dp)) { Text(source.linkText) }
    }
}

@Composable
private fun WhereToWatch(providers: CountryProviders?) {
    val context = LocalContext.current
    val groups = providers?.groups.orEmpty()
    Column {
        SectionTitle("Where to watch in ${Graph.tmdb.regionName}")
        if (groups.isEmpty()) {
            Text(
                "TMDB does not list any service for this title in your country.",
                Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            groups.forEach { (name, list) ->
                Row(Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name,
                        Modifier.width(96.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(end = 16.dp)) {
                        items(list) { provider ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    imageUrl(provider.logoPath, "w92"),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(MaterialTheme.shapes.small)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                )
                                Text(
                                    provider.providerName,
                                    Modifier.padding(start = 6.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
            providers?.link?.let { link ->
                OutlinedButton({ context.openLink(link) }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("Open watch links")
                }
            }
            Text(
                "Where-to-watch data from JustWatch",
                Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun SeasonRow(season: Season, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Picture(imageUrl(season.posterPath, "w154"), "${season.seasonNumber}", Modifier.width(52.dp).aspectRatio(2f / 3f))
        Column(Modifier.padding(start = 14.dp)) {
            Text(season.name, style = MaterialTheme.typography.titleMedium)
            Text(
                listOfNotNull(
                    when (season.episodeCount) {
                        0 -> null // Not known yet.
                        1 -> "1 episode"
                        else -> "${season.episodeCount} episodes"
                    },
                    yearOf(season.airDate),
                ).joinToString("  "),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun Cast(cast: List<CastMember>) {
    if (cast.isEmpty()) return
    Column {
        SectionTitle("Cast")
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(cast) { person ->
                Column(Modifier.width(92.dp)) {
                    Picture(
                        imageUrl(person.profilePath, "w185"),
                        person.name.take(1),
                        Modifier.fillMaxWidth().aspectRatio(4f / 5f),
                    )
                    Text(
                        person.name,
                        Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        person.character.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun SeasonScreen(type: String, seriesId: Int, number: Int, name: String, onBack: () -> Unit) {
    Column {
        TopBar(name, onBack)
        Load("season", { Graph.catalogue.season(type, seriesId, number) }) { season ->
            if (season.episodes.isEmpty()) {
                Message("No episodes are listed for this season yet.")
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = GridPadding, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    items(season.episodes) { EpisodeRow(it) }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(episode: Episode) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Picture(
                imageUrl(episode.stillPath, "w300"),
                "Episode ${episode.episodeNumber}",
                Modifier.width(132.dp).aspectRatio(16f / 9f),
            )
            Column(Modifier.padding(start = 12.dp)) {
                Text("${episode.episodeNumber}. ${episode.name}", style = MaterialTheme.typography.titleMedium)
                Text(
                    listOfNotNull(episode.airDate?.ifEmpty { null }, episode.runtime?.let { "$it min" }).joinToString("  "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (episode.overview.isNotEmpty()) {
            Text(
                episode.overview,
                Modifier.padding(top = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
