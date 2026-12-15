package io.github.snehalmodi.freeview.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.snehalmodi.freeview.Graph
import io.github.snehalmodi.freeview.R
import io.github.snehalmodi.freeview.data.FREE_FILMS
import io.github.snehalmodi.freeview.data.FreeFilm
import io.github.snehalmodi.freeview.data.Title

@Composable
fun WatchlistScreen(onOpen: (Title) -> Unit) {
    val titles by Graph.watchlist.items.collectAsState()
    Column {
        TopBar("Watchlist")
        if (titles.isEmpty()) {
            Message("Nothing saved yet. Open a film or series and tap \"Add to watchlist\".")
        } else {
            LazyVerticalGrid(
                GridCells.Adaptive(104.dp),
                Modifier.fillMaxSize(),
                contentPadding = GridPadding,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(titles, key = { it.key }) { PosterCard(it, { onOpen(it) }) }
            }
        }
    }
}

@Composable
fun FreeFilmsScreen(onPlay: (FreeFilm) -> Unit) {
    Column {
        TopBar("Free films")
        LazyColumn(Modifier.fillMaxSize(), contentPadding = GridPadding, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Text(
                    "Full films you can watch here. They are old films in the public domain, or films their makers share for free. Streamed from the Internet Archive.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(FREE_FILMS, key = { it.tmdbId }) { FreeFilmRow(it) { onPlay(it) } }
        }
    }
}

@Composable
private fun FreeFilmRow(film: FreeFilm, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Play", onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Picture(film.imageUrl, film.title, Modifier.width(128.dp).aspectRatio(4f / 3f))
        Column(Modifier.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(film.title, style = MaterialTheme.typography.titleMedium)
            Text(
                "${film.year}  ${film.licence}",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(film.about, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Both kinds of TMDB key use only these characters. */
private val TmdbKeyPattern = Regex("[A-Za-z0-9._-]{32,}")
private val OmdbKeyPattern = Regex("[A-Za-z0-9]{6,}")

/** Shown in place of the TMDB screens until there is a key. Free films and the watchlist work without one. */
@Composable
fun KeyScreen(onSaved: () -> Unit = {}, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    var tmdb by rememberSaveable { mutableStateOf(Graph.tmdbKey.key.value) }
    var omdb by rememberSaveable { mutableStateOf(Graph.omdbKey.key.value) }
    val tmdbOk = TmdbKeyPattern.matches(tmdb.trim())
    val omdbOk = omdb.isBlank() || OmdbKeyPattern.matches(omdb.trim())

    Column(Modifier.imePadding()) {
        TopBar("Add your keys", onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("FreeView gets film and series details from TMDB. The key is free, and you only do this once.")
            Text(
                "1. Open the TMDB website and sign in, or make a free account.\n" +
                    "2. Go to Settings, then API, and ask for a key.\n" +
                    "3. Copy the API key and paste it below.",
            )
            OutlinedButton({ context.openLink("https://www.themoviedb.org/settings/api") }) { Text("Open TMDB website") }
            KeyField(tmdb, { tmdb = it }, "TMDB key", tmdb.isBlank() || tmdbOk)
            Text("An OMDb key is optional. It adds IMDb and Rotten Tomatoes ratings, and film search when TMDB cannot be reached.")
            OutlinedButton({ context.openLink("https://www.omdbapi.com/apikey.aspx") }) { Text("Open OMDb website") }
            KeyField(omdb, { omdb = it }, "OMDb key (optional)", omdbOk)
            Button(
                {
                    // Save the TMDB key last, because the home screen opens as soon as there is one.
                    Graph.omdbKey.save(omdb.trim())
                    Graph.tmdbKey.save(tmdb.trim())
                    onSaved()
                },
                enabled = tmdbOk && omdbOk,
            ) { Text("Save keys") }
        }
    }
}

@Composable
private fun KeyField(text: String, onChange: (String) -> Unit, label: String, ok: Boolean) {
    OutlinedTextField(
        text,
        onChange,
        Modifier.fillMaxWidth(),
        label = { Text(label) },
        supportingText = { Text(if (ok) "Saved only on this phone." else "This is not a full key. Copy the whole key.") },
        isError = !ok,
        singleLine = true,
    )
}

@Composable
fun AboutScreen(onBack: () -> Unit, onChangeKeys: () -> Unit) {
    val context = LocalContext.current
    Column {
        TopBar("About", onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("FreeView helps you find films and series, watch trailers, and see which service has them. No login and no ads.")
            Image(painterResource(R.drawable.ic_tmdb_logo), contentDescription = "TMDB logo")
            Text("This product uses the TMDB API but is not endorsed or certified by TMDB.")
            Text("Ratings and backup film search come from OMDb. Backup series data comes from TVmaze, under CC BY-SA.")
            Text(
                "Where-to-watch data comes from JustWatch. Free films come from the Internet Archive. " +
                    "Big Buck Bunny and Elephants Dream are by the Blender Foundation, under Creative Commons Attribution.",
            )
            OutlinedButton({ context.openLink("https://www.themoviedb.org") }) { Text("Open TMDB") }
            OutlinedButton({ context.openLink("https://www.tvmaze.com") }) { Text("Open TVmaze") }
            OutlinedButton({ context.openLink("https://www.omdbapi.com") }) { Text("Open OMDb") }
            OutlinedButton(onChangeKeys) { Text("Change keys") }
        }
    }
}
