package io.github.snehalmodi.freeview

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.snehalmodi.freeview.data.Title
import io.github.snehalmodi.freeview.data.freeFilm
import io.github.snehalmodi.freeview.ui.AboutScreen
import io.github.snehalmodi.freeview.ui.DetailScreen
import io.github.snehalmodi.freeview.ui.FilmPlayerScreen
import io.github.snehalmodi.freeview.ui.FreeFilmsScreen
import io.github.snehalmodi.freeview.ui.FreeViewTheme
import io.github.snehalmodi.freeview.ui.GenreScreen
import io.github.snehalmodi.freeview.ui.HomeScreen
import io.github.snehalmodi.freeview.ui.KeyScreen
import io.github.snehalmodi.freeview.ui.LocalChangeKey
import io.github.snehalmodi.freeview.ui.SearchScreen
import io.github.snehalmodi.freeview.ui.SeasonScreen
import io.github.snehalmodi.freeview.ui.TrailerScreen
import io.github.snehalmodi.freeview.ui.WatchlistScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent { FreeViewTheme { FreeView() } }
    }
}

private enum class Tab(val route: String, val label: String, @param:DrawableRes val icon: Int) {
    Home("home", "Home", R.drawable.ic_home),
    Search("search", "Search", R.drawable.ic_search),
    Free("free", "Free films", R.drawable.ic_film),
    Watchlist("watchlist", "Watchlist", R.drawable.ic_bookmark),
}

@Composable
private fun FreeView() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val currentTab = Tab.entries.find { it.route == entry?.destination?.route }

    CompositionLocalProvider(LocalChangeKey provides { nav.navigate("key") }) {
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            bottomBar = { if (currentTab != null) TabBar(currentTab, nav::openTab) },
        ) { padding ->
            Screens(nav, Modifier.padding(padding).consumeWindowInsets(padding))
        }
    }
}

@Composable
private fun TabBar(current: Tab, onSelect: (Tab) -> Unit) {
    NavigationBar {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == current,
                onClick = { onSelect(tab) },
                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                label = { Text(tab.label) },
            )
        }
    }
}

private fun NavController.openTab(tab: Tab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun Screens(nav: NavHostController, modifier: Modifier) {
    val back: () -> Unit = { nav.popBackStack() }
    val open: (Title) -> Unit = { nav.navigate("title/${it.type}/${it.id}") }

    NavHost(nav, startDestination = Tab.Home.route, modifier = modifier) {
        composable(Tab.Home.route) {
            NeedsKey {
                HomeScreen(
                    onOpen = open,
                    onGenre = { type, genre -> nav.navigate("genre/$type/${genre.id}/${Uri.encode(genre.name)}") },
                    onAbout = { nav.navigate("about") },
                )
            }
        }
        composable(Tab.Search.route) { NeedsKey { SearchScreen(open) } }
        composable(Tab.Free.route) { FreeFilmsScreen { nav.navigate("play/${it.tmdbId}") } }
        composable(Tab.Watchlist.route) { WatchlistScreen(open) }

        composable("genre/{type}/{id}/{name}") {
            GenreScreen(it.text("type"), it.number("id"), it.text("name"), open, back)
        }
        composable("title/{type}/{id}") { entry ->
            val type = entry.text("type")
            val id = entry.number("id")
            DetailScreen(
                type = type,
                id = id,
                onBack = back,
                onOpen = open,
                onTrailer = { nav.navigate("trailer/${Uri.encode(it)}") },
                onPlayFree = { nav.navigate("play/$it") },
                onSeason = { nav.navigate("season/$type/$id/${it.seasonNumber}/${Uri.encode(it.name.ifEmpty { "Season" })}") },
            )
        }
        composable("season/{type}/{id}/{number}/{name}") {
            SeasonScreen(it.text("type"), it.number("id"), it.number("number"), it.text("name"), back)
        }
        composable("trailer/{key}") { TrailerScreen(it.text("key"), back) }
        composable("play/{id}") { entry -> freeFilm(entry.number("id"))?.let { FilmPlayerScreen(it, back) } }
        composable("about") { AboutScreen(back, onChangeKeys = { nav.navigate("key") }) }
        composable("key") {
            // Start over from a fresh home screen, so nothing loaded with the old key stays.
            KeyScreen(onSaved = { nav.navigate(Tab.Home.route) { popUpTo(0) { inclusive = true } } }, onBack = back)
        }
    }
}

/** Shows the key screen until there is a TMDB key. */
@Composable
private fun NeedsKey(content: @Composable () -> Unit) {
    val key by Graph.tmdbKey.key.collectAsState()
    if (key.isEmpty()) KeyScreen() else content()
}

private fun NavBackStackEntry.text(name: String) = arguments?.getString(name).orEmpty()
private fun NavBackStackEntry.number(name: String) = text(name).toInt()
