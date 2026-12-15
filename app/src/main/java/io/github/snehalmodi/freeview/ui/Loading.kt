package io.github.snehalmodi.freeview.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.snehalmodi.freeview.data.ApiException
import io.github.snehalmodi.freeview.data.Page
import io.github.snehalmodi.freeview.data.Title
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Failed(val error: ApiException) : LoadState<Nothing>
    data class Ready<T>(val value: T) : LoadState<T>
}

/** Loads one thing and keeps it while its screen is on the back stack, so going back does not reload. */
class LoadViewModel<T>(private val load: suspend () -> T) : ViewModel() {
    var state by mutableStateOf<LoadState<T>>(LoadState.Loading)
        private set

    init {
        retry()
    }

    fun retry() {
        state = LoadState.Loading
        viewModelScope.launch {
            state = try {
                LoadState.Ready(load())
            } catch (e: ApiException) {
                LoadState.Failed(e)
            }
        }
    }
}

@Composable
fun <T> Load(key: String, load: suspend () -> T, content: @Composable (T) -> Unit) {
    val model = viewModel(key = key) { LoadViewModel(load) }
    when (val state = model.state) {
        LoadState.Loading -> Spinner()
        is LoadState.Failed -> ErrorMessage(state.error, onRetry = model::retry)
        is LoadState.Ready -> content(state.value)
    }
}

/** A long list that loads more pages as you scroll. */
class PagedViewModel : ViewModel() {
    var items by mutableStateOf<List<Title>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<ApiException?>(null)
        private set

    /** True when these titles came from the backup services. */
    var fromBackup by mutableStateOf(false)
        private set

    private var source: Any? = null
    private var loadPage: (suspend (Int) -> Page)? = null
    private var nextPage = 1
    private var lastPage = 1
    private var job: Job? = null

    /** Starts again from page one, unless this source is already showing. A null loader clears the list. */
    fun show(source: Any, loader: (suspend (Int) -> Page)?) {
        if (source == this.source) return
        this.source = source
        job?.cancel()
        loading = false
        error = null
        items = emptyList()
        fromBackup = false
        loadPage = loader
        nextPage = 1
        lastPage = 1
        loadMore()
    }

    fun loadMore() {
        val loader = loadPage ?: return
        if (loading || nextPage > lastPage) return
        loading = true
        error = null
        job = viewModelScope.launch {
            try {
                // A search page can be empty once people are filtered out, so keep going until something new shows.
                do {
                    val page = loader(nextPage)
                    val before = items.size
                    fromBackup = page.fromBackup
                    items = (items + page.results).distinctBy { it.key }
                    nextPage++
                    lastPage = minOf(page.totalPages, 500) // TMDB refuses pages above 500.
                } while (items.size == before && nextPage <= lastPage)
            } catch (e: ApiException) {
                error = e
            }
            loading = false
        }
    }
}

@Composable
fun Spinner(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
fun ErrorMessage(error: ApiException, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val changeKey = LocalChangeKey.current
    Message(error.message.orEmpty(), modifier) {
        if (error.badKey) {
            Button(onClick = changeKey) { Text("Enter key again") }
        } else {
            Button(onClick = onRetry) { Text("Try again") }
        }
    }
}

@Composable
fun Message(text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action()
    }
}
