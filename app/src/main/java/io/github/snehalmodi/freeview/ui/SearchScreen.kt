package io.github.snehalmodi.freeview.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.snehalmodi.freeview.Graph
import io.github.snehalmodi.freeview.R
import io.github.snehalmodi.freeview.data.Title
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(onOpen: (Title) -> Unit) {
    val model = viewModel { PagedViewModel() }
    var query by rememberSaveable { mutableStateOf("") }
    var searched by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val wanted = query.trim()

    LaunchedEffect(wanted) {
        // Wait until typing pauses, so each letter is not its own search.
        if (wanted.isNotEmpty() && wanted != searched) delay(400)
        searched = wanted
        model.show(wanted, if (wanted.isEmpty()) null else { page -> Graph.catalogue.search(wanted, page) })
    }

    Column {
        TopBar("Search")
        OutlinedTextField(
            query,
            { query = it },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            placeholder = { Text("Film or series name") },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            trailingIcon = { if (query.isNotEmpty()) IconAction(R.drawable.ic_close, "Clear search", { query = "" }) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        )
        if (model.fromBackup) {
            Text(
                "TMDB could not be reached. Showing series from TVmaze and films from OMDb.",
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        PagedGrid(
            model,
            onOpen,
            empty = if (searched.isEmpty()) "Type a name to find films and series." else "Nothing found for \"$searched\".",
        )
    }
}
