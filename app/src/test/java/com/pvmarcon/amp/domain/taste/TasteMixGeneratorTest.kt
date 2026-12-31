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
        val fillerForDaily = (1..20).map { i ->
            song(
                id = "daily_$i",
                artist = "Popular Artist ${(i - 1) % 10}",
                genre = "Pop",
                playCount = 100L + i,
                isStarred = true
            )
        }
        val candidates = listOf(
            song(id = "heavy1", artist = "Artist A", genre = "Synthwave", playCount = 45),
            song(id = "heavy2", artist = "Artist B", genre = "Synthwave", playCount = 30),
            song(id = "zero1", artist = "Artist C", genre = "Synthwave", playCount = 0),
            song(id = "zero2", artist = "Artist D", genre = "Synthwave", playCount = 0),
            song(id = "low1", artist = "Artist E", genre = "Synthwave", playCount = 1)
        )
        val songs = fillerForDaily + candidates
        val edges = listOf(
            TasteEdge(
                sourceId = TasteMixGenerator.USER_NODE_ID,
                targetId = "pop",
                relationType = TasteRelationType.GENRE_AFFINITY,
                weight = 10.0,
                updatedAtMs = baseNowMs
            ),
            TasteEdge(
                sourceId = TasteMixGenerator.USER_NODE_ID,
                targetId = "synthwave",
                relationType = TasteRelationType.GENRE_AFFINITY,
                weight = 1.0,
                updatedAtMs = baseNowMs
            )
        )

        val rediscovery = TasteMixGenerator.generateMixes(songs, edges, baseNowMs)
            .first { it.category == MixCategory.REDISCOVERY }

        assertEquals("Forgotten Gems", rediscovery.title)
        val topTwoIds = rediscovery.songs.take(2).map { it.id }.toSet()
        assertEquals(setOf("zero1", "zero2"), topTwoIds)
        assertEquals("low1", rediscovery.songs[2].id)
    }

    @Test
    fun `artist focus mix centers on top affinity artist and includes connected tracks`() {
        val daftSongs = (1..5).map { i ->
            song(id = "dp$i", artist = "Daft Punk", genre = "Electronic", playCount = 10)
        }
        val connectedSongs = listOf(
            song(id = "linked", artist = "Parcels", genre = "Funk", playCount = 10),
            song(id = "same_genre_1", artist = "Justice", genre = "Electronic", playCount = 10),
            song(id = "same_genre_2", artist = "Air", genre = "Electronic", playCount = 10),
            song(id = "same_genre_3", artist = "Phoenix", genre = "Electronic", playCount = 10)
        )
        val dailyFiller = (1..20).map { i ->
            song(
                id = "unrelated_rock_$i",
                artist = "Rock Artist ${(i - 1) % 10}",
                genre = "Rock",
                playCount = 100L,
                isStarred = true
            )
        }
        val rediscoveryFiller = (1..20).map { i ->
            song(
                id = "unrelated_jazz_$i",
                artist = "Jazz Artist ${(i - 1) % 10}",
                genre = "Jazz",
                playCount = 0L,
                isStarred = false
            )
        }
        val songs = daftSongs + connectedSongs + dailyFiller + rediscoveryFiller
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

        assertEquals("Focus on Daft Punk", focus.title)
        assertEquals("Daft Punk", focus.focusArtistName)
        val ids = focus.songs.map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf("dp1", "dp2", "linked", "same_genre_1")))
        assertTrue(
            "Unrelated genre tracks without edge should not be included",
            ids.none { it.startsWith("unrelated_") }
        )
    }

    @Test
    fun `daily mix and rediscovery mix have zero track overlap on a 60-song multi-artist library`() {
        val songs = (0 until 60).map { i ->
            val artistIndex = i % 10
            song(
                id = "s_$i",
                artist = "Artist $artistIndex",
                genre = if (artistIndex % 2 == 0) "Electronic" else "Indie",
                playCount = (i % 7).toLong(),
                isStarred = i % 9 == 0
            )
        }
        val edges = listOf(
            TasteEdge(
                sourceId = TasteMixGenerator.USER_NODE_ID,
                targetId = "artist 0",
                relationType = TasteRelationType.ARTIST_AFFINITY,
                weight = 8.0,
                updatedAtMs = baseNowMs
            )
        )

        val mixes = TasteMixGenerator.generateMixes(songs, edges, baseNowMs)
        val daily = mixes.first { it.category == MixCategory.DAILY_MIX }
        val rediscovery = mixes.first { it.category == MixCategory.REDISCOVERY }

        assertEquals("Daily Mix", daily.title)
        assertEquals("Forgotten Gems", rediscovery.title)

        val dailyIds = daily.songs.map { it.id }.toSet()
        val rediscoveryIds = rediscovery.songs.map { it.id }.toSet()
        assertTrue(
            "Daily Mix and Rediscovery Mix must have zero overlapping tracks",
            (dailyIds intersect rediscoveryIds).isEmpty()
        )

        val focus = mixes.firstOrNull { it.category == MixCategory.ARTIST_FOCUS }
        if (focus != null) {
            val usedIds = dailyIds + rediscoveryIds
            val overlapCount = focus.songs.count { it.id in usedIds }
            assertTrue(
                "Artist Focus overlap ($overlapCount/${focus.songs.size}) must be < 50%",
                overlapCount * 2 < focus.songs.size
            )
        }
    }

    @Test
    fun `per-artist cap prevents a single artist from dominating daily mix`() {
        val dominantArtistSongs = (1..15).map { i ->
            song(
                id = "dom_$i",
                artist = "Daft Punk",
                genre = "Electronic",
                playCount = 50L + i,
                isStarred = true
            )
        }
        val otherArtistSongs = (1..15).map { i ->
            song(
                id = "other_$i",
                artist = "Other Artist ${(i - 1) % 5}",
                genre = "Electronic",
                playCount = 5L
            )
        }
        val edges = listOf(
            TasteEdge(
                sourceId = TasteMixGenerator.USER_NODE_ID,
                targetId = "daft punk",
                relationType = TasteRelationType.ARTIST_AFFINITY,
                weight = 20.0,
                updatedAtMs = baseNowMs
            )
        )

        val daily = TasteMixGenerator.generateMixes(dominantArtistSongs + otherArtistSongs, edges, baseNowMs)
            .first { it.category == MixCategory.DAILY_MIX }

        val dominantCount = daily.songs.count { it.artist == "Daft Punk" }
        assertTrue("Expected at most 3 tracks per artist in Daily Mix, got $dominantCount", dominantCount <= 3)
    }

    @Test
    fun `small or single-artist library does not emit duplicate mixes`() {
        val tinyLibrary = (1..2).map { i -> song(id = "t_$i", artist = "Artist $i") }
        assertTrue(TasteMixGenerator.generateMixes(tinyLibrary, emptyList(), baseNowMs).isEmpty())

        val smallLibrary = (1..5).map { i -> song(id = "s_$i", artist = "Artist ${i % 3}") }
        val smallMixes = TasteMixGenerator.generateMixes(smallLibrary, emptyList(), baseNowMs)
        assertEquals(1, smallMixes.size)
        assertEquals(MixCategory.DAILY_MIX, smallMixes.first().category)

        val singleArtistLibrary = (1..10).map { i -> song(id = "solo_$i", artist = "Solo Artist") }
        val singleArtistMixes = TasteMixGenerator.generateMixes(singleArtistLibrary, emptyList(), baseNowMs)
        assertEquals(1, singleArtistMixes.size)
        assertEquals(MixCategory.DAILY_MIX, singleArtistMixes.first().category)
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
        assertTrue(morningPick!!.headlineLabel in setOf("Featured Today", "Rediscover Today"))
        assertEquals(morningPick.headlineLabel == "Rediscover Today", morningPick.isRediscovery)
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
