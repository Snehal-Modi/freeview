package io.github.snehalmodi.freeview.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import io.github.snehalmodi.freeview.R
import io.github.snehalmodi.freeview.data.Title
import io.github.snehalmodi.freeview.data.imageUrl
import java.util.Locale

/** Takes the user to the screen where the TMDB key is typed. */
val LocalChangeKey = staticCompositionLocalOf<() -> Unit> { {} }

val GridPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)

@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, logo: Boolean = false, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 64.dp)
            .padding(start = if (onBack == null) 16.dp else 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconAction(R.drawable.ic_back, "Back", onBack)
        if (logo) {
            Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.padding(end = 10.dp).height(36.dp))
        }
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

@Composable
fun IconAction(@DrawableRes icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier) { Icon(painterResource(icon), contentDescription = label) }
}

/** An image over a plain panel. The fallback text stays visible when there is no image or it cannot load. */
@Composable
fun Picture(url: String?, fallback: String, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            fallback,
            Modifier.padding(8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
        if (url != null) {
            AsyncImage(url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun PosterCard(title: Title, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)) {
        Picture(imageUrl(title.posterPath, "w342"), title.label, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
        Text(
            title.label,
            Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOfNotNull(title.year, rating(title.voteAverage)).joinToString("  "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

fun rating(average: Double): String? = if (average > 0) "★ " + String.format(Locale.US, "%.1f", average) else null

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 10.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
fun PosterRow(heading: String, titles: List<Title>, onOpen: (Title) -> Unit) {
    if (titles.isEmpty()) return
    Column {
        SectionTitle(heading)
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(titles) { PosterCard(it, { onOpen(it) }, Modifier.width(124.dp)) }
        }
    }
}

@Composable
fun PagedGrid(model: PagedViewModel, onOpen: (Title) -> Unit, empty: String, modifier: Modifier = Modifier) {
    val error = model.error
    if (model.items.isEmpty()) {
        when {
            error != null -> ErrorMessage(error, model::loadMore, modifier)
            model.loading -> Spinner(modifier)
            else -> Message(empty, modifier)
        }
        return
    }
    val grid = rememberLazyGridState()
    val nearEnd by remember {
        derivedStateOf {
            val info = grid.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 9
        }
    }
    LaunchedEffect(nearEnd, model.items.size) { if (nearEnd && model.error == null) model.loadMore() }

    LazyVerticalGrid(
        GridCells.Adaptive(104.dp),
        modifier.fillMaxSize(),
        state = grid,
        contentPadding = GridPadding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(model.items, key = { it.key }) { PosterCard(it, { onOpen(it) }) }
        if (error != null) item(span = { GridItemSpan(maxLineSpan) }) { ErrorMessage(error, model::loadMore) }
    }
}

fun Context.openLink(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "No app on this phone can open the link", Toast.LENGTH_LONG).show()
    }
}
