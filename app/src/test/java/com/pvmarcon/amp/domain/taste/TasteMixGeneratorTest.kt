package com.pvmarcon.amp.domain.taste

import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.MixCategory
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.TasteEdge
import com.pvmarcon.amp.domain.model.TasteRelationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TasteMixGeneratorTest {

    private val msPerDay = 86_400_000L
    private val baseNowMs = 20_500L * msPerDay

    @Test
    fun `computeDecayedWeight halves weight after one half-life`() {
        val updatedAt = baseNowMs - (21L * msPerDay)

        val decayed = TasteMixGenerator.computeDecayedWeight(
            weight = 10.0,
            updatedAtMs = updatedAt,
            nowMs = baseNowMs,
            halfLifeDays = 21.0
        )

        assertEquals(5.0, decayed, 1e-6)
    }

    @Test
    fun `computeDecayedWeight quarters weight after two half-lives and clamps future timestamps`() {
        val twoHalfLivesAgo = baseNowMs - (42L * msPerDay)
        val futureTime = baseNowMs + (5L * msPerDay)

        val decayedOld = TasteMixGenerator.computeDecayedWeight(
            weight = 8.0,
            updatedAtMs = twoHalfLivesAgo,
            nowMs = baseNowMs,
            halfLifeDays = 21.0
        )
        val decayedFuture = TasteMixGenerator.computeDecayedWeight(
            weight = 8.0,
            updatedAtMs = futureTime,
            nowMs = baseNowMs,
            halfLifeDays = 21.0
        )

        assertEquals(2.0, decayedOld, 1e-6)
        assertEquals(8.0, decayedFuture, 1e-6)
    }

    @Test
    fun `daily mix applies artist diversity spacing so same artist is never back to back when alternatives exist`() {
        val songs = listOf(
            song(id = "s1", artist = "Daft Punk", genre = "Electronic"),
            song(id = "s2", artist = "Daft Punk", genre = "Electronic"),
            song(id = "s3", artist = "Daft Punk", genre = "Electronic"),
            song(id = "s4", artist = "Kavinsky", genre = "Synthwave"),
            song(id = "s5", artist = "Justice", genre = "Electronic"),
            song(id = "s6", artist = "Air", genre = "Electronic")
        )
        val edges = listOf(
            TasteEdge(
                sourceId = TasteMixGenerator.USER_NODE_ID,
                targetId = "daft punk",
                relationType = TasteRelationType.ARTIST_AFFINITY,
                weight = 10.0,
                updatedAtMs = baseNowMs
            )
        )

        val mixes = TasteMixGenerator.generateMixes(songs, edges, baseNowMs)
        val daily = mixes.first { it.category == MixCategory.DAILY_MIX }

        assertEquals(6, daily.songs.size)
        for (i in 0 until daily.songs.lastIndex) {
            assertNotEquals(
                "Adjacent tracks at index $i and ${i + 1} should not share artist",
                daily.songs[i].artist,
                daily.songs[i + 1].artist
            )
        }
    }

    @Test
    fun `daily mix demotes songs with early skip penalty`() {
        val songs = listOf(
            song(id = "skipped", artist = "Daft Punk", genre = "Electronic", isStarred = true),
            song(id = "loved", artist = "Daft Punk", genre = "Electronic", isStarred = true),
            song(id = "other", artist = "Kavinsky", genre = "Synthwave")
        )
        val edges = listOf(
            TasteEdge(
                sourceId = TasteMixGenerator.USER_NODE_ID,
                targetId = "daft punk",
                relationType = TasteRelationType.ARTIST_AFFINITY,
                weight = 5.0,
                updatedAtMs = baseNowMs
            ),
            TasteEdge(
                sourceId = TasteMixGenerator.USER_NODE_ID,
                targetId = "skipped",
                relationType = TasteRelationType.EARLY_SKIP,
                weight = 5.0,
                updatedAtMs = baseNowMs
            )
        )

        val daily = TasteMixGenerator.generateMixes(songs, edges, baseNowMs)
            .first { it.category == MixCategory.DAILY_MIX }

        val lovedIdx = daily.songs.indexOfFirst { it.id == "loved" }
        val skippedIdx = daily.songs.indexOfFirst { it.id == "skipped" }
        assertTrue("Expected non-skipped song ($lovedIdx) before early-skipped song ($skippedIdx)", lovedIdx < skippedIdx)
    }

    @Test
    fun `rediscovery mix prioritizes songs with lowest playCount`() {
        val songs = listOf(
            song(id = "heavy1", artist = "Artist A", genre = "Synthwave", playCount = 45),
            song(id = "heavy2", artist = "Artist B", genre = "Synthwave", playCount = 30),
            song(id = "zero1", artist = "Artist C", genre = "Synthwave", playCount = 0),
            song(id = "zero2", artist = "Artist D", genre = "Synthwave", playCount = 0),
            song(id = "low1", artist = "Artist E", genre = "Synthwave", playCount = 1)
        )
        val edges = listOf(
            TasteEdge(
                sourceId = TasteMixGenerator.USER_NODE_ID,
                targetId = "synthwave",
                relationType = TasteRelationType.GENRE_AFFINITY,
                weight = 4.0,
                updatedAtMs = baseNowMs
            )
        )

        val rediscovery = TasteMixGenerator.generateMixes(songs, edges, baseNowMs)
            .first { it.category == MixCategory.REDISCOVERY }

        val topTwoIds = rediscovery.songs.take(2).map { it.id }.toSet()
        assertEquals(setOf("zero1", "zero2"), topTwoIds)
        assertEquals("low1", rediscovery.songs[2].id)
    }

    @Test
    fun `artist focus mix centers on top affinity artist and includes connected tracks`() {
        val songs = listOf(
            song(id = "dp1", artist = "Daft Punk", genre = "Electronic"),
            song(id = "dp2", artist = "Daft Punk", genre = "Electronic"),
            song(id = "linked", artist = "Parcels", genre = "Funk"),
            song(id = "same_genre", artist = "Justice", genre = "Electronic"),
            song(id = "unrelated", artist = "Miles Davis", genre = "Jazz")
        )
        val edges = listOf(
            TasteEdge(
                sourceId = TasteMixGenerator.USER_NODE_ID,
                targetId = "daft punk",
                relationType = TasteRelationType.ARTIST_AFFINITY,
                weight = 6.0,
                updatedAtMs = baseNowMs
            ),
            TasteEdge(
                sourceId = "dp1",
                targetId = "linked",
                relationType = TasteRelationType.SONG_FOLLOWED_BY,
                weight = 3.0,
                updatedAtMs = baseNowMs
            )
        )

        val focus = TasteMixGenerator.generateMixes(songs, edges, baseNowMs)
            .first { it.category == MixCategory.ARTIST_FOCUS }

        assertEquals("Foco em Daft Punk", focus.title)
        val ids = focus.songs.map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf("dp1", "dp2", "linked", "same_genre")))
        assertTrue("Unrelated genre track without edge should not be included", "unrelated" !in ids)
    }

    @Test
    fun `pickFeaturedAlbum is deterministic within the same day and returns null when empty`() {
        assertNull(TasteMixGenerator.pickFeaturedAlbum(emptyList(), emptyList(), baseNowMs))

        val albums = listOf(
            album(id = "a1", title = "Discovery", artist = "Daft Punk", genre = "Electronic", year = 2001),
            album(id = "a2", title = "OutRun", artist = "Kavinsky", genre = "Synthwave", year = 2013),
            album(id = "a3", title = "Cross", artist = "Justice", genre = "Electronic", year = 2007),
            album(id = "a4", title = "Moon Safari", artist = "Air", genre = "Downtempo", year = 1998)
        )
        val edges = listOf(
            TasteEdge(
                sourceId = TasteMixGenerator.USER_NODE_ID,
                targetId = "synthwave",
                relationType = TasteRelationType.GENRE_AFFINITY,
                weight = 8.0,
                updatedAtMs = baseNowMs
            )
        )

        val morningPick = TasteMixGenerator.pickFeaturedAlbum(albums, edges, baseNowMs + 3_600_000L)
        val eveningPick = TasteMixGenerator.pickFeaturedAlbum(albums, edges, baseNowMs + 60_000_000L)
        val reversedInputPick = TasteMixGenerator.pickFeaturedAlbum(albums.reversed(), edges, baseNowMs + 3_600_000L)

        assertNotNull(morningPick)
        assertEquals(morningPick, eveningPick)
        assertEquals(morningPick, reversedInputPick)
        assertTrue(morningPick!!.headlineLabel in setOf("Destaque do dia", "Redescubra hoje"))
        assertTrue(morningPick.reason.isNotBlank())
    }

    private fun song(
        id: String,
        artist: String,
        genre: String? = null,
        playCount: Long = 0L,
        isStarred: Boolean = false
    ): Song = Song(
        id = id,
        title = "Track $id",
        artist = artist,
        artistId = "ar_${artist.lowercase().replace(" ", "_")}",
        album = "Album $artist",
        albumId = "al_${artist.lowercase().replace(" ", "_")}",
        trackNumber = 1,
        durationSeconds = 210,
        year = 2020,
        genre = genre,
        coverArtId = "cov_$id",
        isStarred = isStarred,
        playCount = playCount
    )

    private fun album(
        id: String,
        title: String,
        artist: String,
        genre: String? = null,
        year: Int? = null,
        isStarred: Boolean = false
    ): Album = Album(
        id = id,
        title = title,
        artist = artist,
        artistId = "ar_${artist.lowercase().replace(" ", "_")}",
        year = year,
        genre = genre,
        songCount = 10,
        durationSeconds = 2400,
        coverArtId = "cov_$id",
        isStarred = isStarred
    )
}
