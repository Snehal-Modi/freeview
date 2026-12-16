package io.github.snehalmodi.freeview

import io.github.snehalmodi.freeview.data.ApiException
import io.github.snehalmodi.freeview.data.Catalogue
import io.github.snehalmodi.freeview.data.OMDB_MOVIE
import io.github.snehalmodi.freeview.data.OmdbApi
import io.github.snehalmodi.freeview.data.Rating
import io.github.snehalmodi.freeview.data.TVMAZE_TV
import io.github.snehalmodi.freeview.data.TmdbApi
import io.github.snehalmodi.freeview.data.TvMazeApi
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class CatalogueTest {
    private val server = MockWebServer()
    private val client = OkHttpClient()
    private val deadAddress = "http://127.0.0.1:1/"

    @Before fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.url
                val path = url.encodedPath
                val body = when {
                    path == "/3/search/multi" && url.queryParameter("api_key") == "bad" -> return MockResponse(code = 401)
                    path == "/3/search/multi" -> """{"results":[{"id":1,"media_type":"movie","title":"From TMDB"}]}"""
                    path == "/omdb/" && url.queryParameter("s") == "sholay" ->
                        """{"Search":[{"Title":"Sholay","Year":"1975","imdbID":"tt0073707","Type":"movie","Poster":"N/A"}],"totalResults":"11","Response":"True"}"""
                    path == "/omdb/" && url.queryParameter("s") != null -> """{"Response":"False","Error":"Movie not found!"}"""
                    path == "/omdb/" && url.queryParameter("i") == "tt0073707" ->
                        """{"Title":"Sholay","Year":"1975","Runtime":"204 min","Genre":"Action, Drama","Actors":"A, B","Plot":"N/A",
                        "Poster":"https://example.org/p.jpg","imdbRating":"8.1",
                        "Ratings":[{"Source":"Internet Movie Database","Value":"8.1/10"},{"Source":"Rotten Tomatoes","Value":"92%"}],"Response":"True"}"""
                    path == "/maze/search/shows" ->
                        """[{"score":0.9,"show":{"id":47014,"name":"Panchayat","premiered":"2020-04-03","rating":{"average":null},"image":null}}]"""
                    path == "/maze/shows" ->
                        """[{"id":1,"name":"Smaller","weight":10,"genres":["Comedy"],"image":{"medium":"m","original":"o"}},
                        {"id":2,"name":"Bigger","weight":90,"genres":["Crime"],"image":{"medium":"m","original":"o"}},
                        {"id":3,"name":"No picture","weight":99,"image":null}]"""
                    path == "/maze/shows/47014" ->
                        """{"id":47014,"url":"https://www.tvmaze.com/shows/47014/panchayat","name":"Panchayat","genres":["Drama"],
                        "summary":"<p><b>Panchayat</b> is set in a village &amp; office.</p>","externals":{"imdb":"tt12004706"},
                        "_embedded":{"cast":[{"person":{"name":"Actor","image":null},"character":{"name":"Abhishek"}}],
                        "seasons":[{"number":1,"name":"","episodeOrder":8},{"number":2,"name":"","episodeOrder":null}]}}"""
                    path == "/maze/shows/47014/episodes" ->
                        """[{"season":1,"number":1,"name":"One","summary":null},{"season":2,"number":1,"name":"Two","summary":"<p>Text</p>"}]"""
                    else -> return MockResponse(code = 404)
                }
                return MockResponse(body = body)
            }
        }
        server.start()
    }

    @After fun stop() = server.close()

    private fun catalogue(tmdbKey: String = "good", tmdbUrl: String? = null, omdbKey: String = "key", mazeUrl: String? = null) = Catalogue(
        TmdbApi(listOf(tmdbUrl ?: server.url("/3/").toString()), { tmdbKey }, client, region = "IN"),
        OmdbApi({ omdbKey }, client, server.url("/omdb/").toString()),
        TvMazeApi(client, mazeUrl ?: server.url("/maze/").toString()),
    )

    @Test fun `TMDB is used when it works`() = runBlocking {
        val page = catalogue().search("sholay", 1)
        assertEquals("From TMDB", page.results.single().label)
        assertFalse(page.fromBackup)
    }

    @Test fun `both backups are used when TMDB cannot be reached, best matches first`() = runBlocking {
        val page = catalogue(tmdbUrl = deadAddress).search("sholay", 1)
        assertTrue(page.fromBackup)
        assertEquals(listOf("$OMDB_MOVIE-73707", "$TVMAZE_TV-47014"), page.results.map { it.key })
        assertEquals(2, page.totalPages)
    }

    @Test fun `series are still found without an OMDb key`() = runBlocking {
        val page = catalogue(tmdbUrl = deadAddress, omdbKey = "").search("panchayat", 1)
        assertEquals("Panchayat", page.results.single().label)
    }

    @Test fun `search works with no TMDB key and with a refused one`() = runBlocking {
        for (key in listOf("", "bad")) {
            val page = catalogue(tmdbKey = key).search("sholay", 1)
            assertTrue(page.fromBackup)
            assertEquals("Sholay", page.results.first().label)
        }
    }

    @Test fun `home opens with TVmaze series when there is no TMDB key`() = runBlocking {
        val home = catalogue(tmdbKey = "").home()
        assertTrue(home.fromBackup)
        assertEquals(listOf("Bigger", "Smaller"), home.trending.map { it.label })
        assertEquals(listOf("Smaller"), home.rows.first { it.first == "Comedy series" }.second.map { it.label })
    }

    @Test fun `search fails only when nothing can be reached`() = runBlocking {
        try {
            catalogue(tmdbUrl = deadAddress, omdbKey = "", mazeUrl = deadAddress).search("sholay", 1)
            fail("should have thrown")
        } catch (e: ApiException) {
            assertTrue(e.message!!.contains("OMDb key"))
        }
    }

    @Test fun `OMDb film details keep the IMDb id and drop unknown text`() = runBlocking {
        val film = catalogue().details(OMDB_MOVIE, 73707)
        assertEquals("tt0073707", film.externalIds.imdbId)
        assertEquals(204, film.runtime)
        assertEquals("", film.overview)
        assertEquals(listOf("A", "B"), film.credits.cast.map { it.name })
    }

    @Test fun `TVmaze series details and seasons`() = runBlocking {
        val catalogue = catalogue()
        val series = catalogue.details(TVMAZE_TV, 47014)
        assertEquals("Panchayat is set in a village & office.", series.overview)
        assertEquals(listOf("Season 1", "Season 2"), series.seasons.map { it.name })
        assertEquals("Two", catalogue.season(TVMAZE_TV, 47014, 2).episodes.single().name)
    }

    @Test fun `ratings are empty, not an error, when OMDb has no key`() = runBlocking {
        assertEquals(Rating("IMDb", "8.1/10"), catalogue().ratings("tt0073707").first())
        assertTrue(catalogue(omdbKey = "").ratings("tt0073707").isEmpty())
        assertTrue(catalogue().ratings(null).isEmpty())
    }
}
