package io.github.snehalmodi.freeview.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import io.github.snehalmodi.freeview.Graph
import io.github.snehalmodi.freeview.R
import io.github.snehalmodi.freeview.data.FREE_FILMS
import io.github.snehalmodi.freeview.data.Genre
import io.github.snehalmodi.freeview.data.MOVIE
import io.github.snehalmodi.freeview.data.TV
import io.github.snehalmodi.freeview.data.Title
import io.github.snehalmodi.freeview.data.imageUrl

@Composable
fun HomeScreen(
    onOpen: (Title) -> Unit,
    onGenre: (type: String, genre: Genre) -> Unit,
    onPlayFree: (Int) -> Unit,
    onAbout: () -> Unit,
) {
    Column {
        TopBar("FreeView", logo = true) { IconAction(R.drawable.ic_info, "About and keys", onAbout) }
        Load("home", { Graph.catalogue.home() }) { home ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                home.trending.firstOrNull()?.let { top -> item { Hero(top, if (home.fromBackup) "Most popular" else "Number one this week") { onOpen(top) } } }
                item { PosterRow(if (home.fromBackup) "Popular series" else "Trending this week", home.trending.drop(1), onOpen) }
                item { FreeFilmsRow(onPlayFree) }
                item { GenreRow("Films by genre", home.movieGenres) { onGenre(MOVIE, it) } }
                item { GenreRow("Series by genre", home.tvGenres) { onGenre(TV, it) } }
                items(home.rows) { (name, titles) -> PosterRow(name, titles, onOpen) }
            }
        }
    }
}

@Composable
private fun Hero(title: Title, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(320.dp)
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Backdrop(title.backdropPath)
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title.label, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(label, title.year, rating(title.voteAverage)).joinToString("  "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(title.overview, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FreeFilmsRow(onPlay: (Int) -> Unit) {
    Column {
        SectionTitle("Watch full films free")
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(FREE_FILMS, key = { it.tmdbId }) { film ->
                Column(Modifier.width(168.dp).clip(MaterialTheme.shapes.medium).clickable(onClickLabel = "Play") { onPlay(film.tmdbId) }) {
                    Picture(film.imageUrl, film.title, Modifier.fillMaxWidth().aspectRatio(4f / 3f))
                    Text(
                        film.title,
                        Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("${film.year}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** A wide picture that fades into the page, so text on its lower half stays readable. */
@Composable
fun Backdrop(path: String?) {
    AsyncImage(
        imageUrl(path, "w1280"),
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
    )
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0.2f to Color.Transparent,
                0.65f to MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
                1f to MaterialTheme.colorScheme.background,
            ),
        ),
    )
}

@Composable
private fun GenreRow(heading: String, genres: List<Genre>, onClick: (Genre) -> Unit) {
    if (genres.isEmpty()) return
    Column {
        SectionTitle(heading)
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(genres, key = { it.id }) { SuggestionChip({ onClick(it) }, label = { Text(it.name) }) }
        }
    }
}

@Composable
fun GenreScreen(type: String, genreId: Int, name: String, onOpen: (Title) -> Unit, onBack: () -> Unit) {
    val model = viewModel { PagedViewModel() }
    LaunchedEffect(Unit) { model.show(genreId) { page -> Graph.tmdb.byGenre(type, genreId, page) } }
    Column {
        TopBar("$name ${if (type == MOVIE) "films" else "series"}", onBack)
        PagedGrid(model, onOpen, empty = "Nothing found in this genre.")
    }
}
