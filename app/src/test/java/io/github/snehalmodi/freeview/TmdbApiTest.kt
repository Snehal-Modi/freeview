package io.github.snehalmodi.freeview

import io.github.snehalmodi.freeview.data.ApiException
import io.github.snehalmodi.freeview.data.AppJson
import io.github.snehalmodi.freeview.data.FREE_FILMS
import io.github.snehalmodi.freeview.data.MOVIE
import io.github.snehalmodi.freeview.data.TV
import io.github.snehalmodi.freeview.data.Title
import io.github.snehalmodi.freeview.data.TmdbApi
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class TmdbApiTest {
    private val server = MockWebServer()
    private var key = "a".repeat(32)

    @Before fun start() = server.start()
    @After fun stop() = server.close()

    private fun api(vararg before: String) =
        TmdbApi(before.toList() + server.url("/3/").toString(), { key }, OkHttpClient(), region = "IN")

    private fun reply(body: String, code: Int = 200) = server.enqueue(MockResponse(code = code, body = body))

    @Test fun `short key goes in the address`() = runBlocking {
        reply("""{"results":[]}""")
        api().trending()
        val request = server.takeRequest()
        assertEquals(key, request.url.queryParameter("api_key"))
        assertNull(request.headers["Authorization"])
    }

    @Test fun `long token goes in the header only`() = runBlocking {
        key = "b".repeat(200)
        reply("""{"results":[]}""")
        api().trending()
        val request = server.takeRequest()
        assertEquals("Bearer $key", request.headers["Authorization"])
        assertNull(request.url.queryParameter("api_key"))
    }

    @Test fun `search drops people and escapes the query`() = runBlocking {
        reply(
            """{"total_pages":3,"results":[
            {"id":1,"media_type":"movie","title":"Sholay","release_date":"1975-08-15"},
            {"id":2,"media_type":"person","name":"Someone"},
            {"id":3,"media_type":"tv","name":"Panchayat","first_air_date":""}]}""",
        )
        val page = api().search("tom & jerry", 2)
        assertEquals(listOf("movie-1", "tv-3"), page.results.map { it.key })
        assertEquals(listOf("1975", null), page.results.map { it.year })
        assertEquals(3, page.totalPages)
        assertEquals("tom & jerry", server.takeRequest().url.queryParameter("query"))
    }

    @Test fun `details read trailer, seasons and providers, and survive nulls`() = runBlocking {
        reply(
            """{"id":9,"name":"Show","poster_path":null,"runtime":null,"overview":null,
            "seasons":[{"season_number":1,"name":"Season 1","episode_count":8,"air_date":null}],
            "videos":{"results":[
              {"key":"tease","site":"YouTube","type":"Teaser","official":true},
              {"key":"fan","site":"YouTube","type":"Trailer","official":false},
              {"key":"vimeo","site":"Vimeo","type":"Trailer","official":true},
              {"key":"best","site":"YouTube","type":"Trailer","official":true}]},
            "watch/providers":{"results":{
              "IN":{"link":"https://example.org","flatrate":[{"provider_id":8,"provider_name":"Netflix"}]},
              "US":{}}}}""",
        )
        val api = api()
        val details = api.details(TV, 9)
        assertEquals("best", details.trailerId)
        assertEquals(8, details.seasons.single().episodeCount)
        assertEquals("", details.overview)
        assertEquals(listOf("Stream"), api.providersFor(details)!!.groups.map { it.first })
        assertTrue(server.takeRequest().url.queryParameter("append_to_response")!!.contains("watch/providers"))
    }

    @Test fun `refused key is reported as a key problem`() = runBlocking {
        reply("{}", 401)
        try {
            api().popular(MOVIE)
            fail("should have thrown")
        } catch (e: ApiException) {
            assertTrue(e.badKey)
        }
    }

    @Test fun `second address is used when the first cannot be reached`() = runBlocking {
        reply("""{"results":[{"id":5,"title":"Film"}]}""")
        assertEquals(5, api("http://127.0.0.1:1/3/").popular(MOVIE).results.single().id)
    }

    @Test fun `a saved title reads back the same`() {
        val title = Title(1, name = "Panchayat", posterPath = "/a.jpg", firstAirDate = "2020-04-03", mediaType = TV)
        assertEquals(title, AppJson.decodeFromString<Title>(AppJson.encodeToString(title)))
    }

    @Test fun `free films are unique, and old ones are out of copyright in India`() {
        assertEquals(FREE_FILMS.size, FREE_FILMS.map { it.tmdbId }.toSet().size)
        assertTrue(FREE_FILMS.filter { it.licence == "Public domain" }.all { it.year <= 1964 })
    }
}
