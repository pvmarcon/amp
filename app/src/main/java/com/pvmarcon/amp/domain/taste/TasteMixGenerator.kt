package com.pvmarcon.amp.domain.taste

import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.FeaturedAlbumPick
import com.pvmarcon.amp.domain.model.GeneratedMix
import com.pvmarcon.amp.domain.model.MixCategory
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.TasteEdge
import com.pvmarcon.amp.domain.model.TasteRelationType
import kotlin.math.ln
import kotlin.math.pow
import kotlin.random.Random

/**
 * Pure Kotlin local taste graph engine that scores library tracks with temporal decay
 * to generate Spotify-style mixes and a daily editorial featured album pick.
 */
object TasteMixGenerator {

    const val USER_NODE_ID = "user"
    const val DEFAULT_HALF_LIFE_DAYS = 21.0

    private const val MS_PER_DAY = 86_400_000L
    private const val MAX_DAILY_MIX_SONGS = 20
    private const val MAX_REDISCOVERY_SONGS = 20
    private const val MAX_ARTIST_FOCUS_SONGS = 15
    private const val MAX_PRIMARY_ARTIST_FOCUS_SONGS = 9
    private const val REDISCOVERY_SEED_SALT = 0x51A7_3C29L
    private const val FEATURED_ALBUM_SEED_SALT = 0x2F9B_4E1DL

    fun normalizeKey(raw: String): String = raw.trim().lowercase()

    /**
     * Applies exponential half-life decay so recent listening signals outweigh older ones.
     */
    fun computeDecayedWeight(
        weight: Double,
        updatedAtMs: Long,
        nowMs: Long,
        halfLifeDays: Double = DEFAULT_HALF_LIFE_DAYS
    ): Double {
        if (weight <= 0.0) return 0.0
        if (halfLifeDays <= 0.0) return weight
        val ageMs = (nowMs - updatedAtMs).coerceAtLeast(0L)
        val ageDays = ageMs.toDouble() / MS_PER_DAY.toDouble()
        return weight * 0.5.pow(ageDays / halfLifeDays)
    }

    /**
     * Generates up to 3 non-empty personalized mixes from the local library and taste graph.
     */
    fun generateMixes(
        songs: List<Song>,
        edges: List<TasteEdge>,
        nowMs: Long
    ): List<GeneratedMix> {
        if (songs.isEmpty()) return emptyList()

        val index = TasteGraphIndex.from(edges, nowMs)
        val daySeed = nowMs / MS_PER_DAY

        return buildList {
            buildDailyMix(songs, index, daySeed)?.let(::add)
            buildRediscoveryMix(songs, index, daySeed)?.let(::add)
            buildArtistFocusMix(songs, index, daySeed)?.let(::add)
        }
    }

    /**
     * Deterministically picks 1 daily editorial featured album prioritizing high-affinity
     * or rediscovery albums from the local library.
     */
    fun pickFeaturedAlbum(
        albums: List<Album>,
        edges: List<TasteEdge>,
        nowMs: Long
    ): FeaturedAlbumPick? {
        if (albums.isEmpty()) return null

        val index = TasteGraphIndex.from(edges, nowMs)
        val daySeed = nowMs / MS_PER_DAY

        val scored = albums.map { album ->
            val artistScore = index.artistAffinity(album.artist, album.artistId)
            val genreScore = index.genreAffinity(album.genre)
            val starredBoost = if (album.isStarred) 2.0 else 0.0
            ScoredAlbum(
                album = album,
                artistScore = artistScore,
                genreScore = genreScore,
                totalScore = artistScore * 2.5 + genreScore * 1.5 + starredBoost
            )
        }.sortedWith(
            compareByDescending<ScoredAlbum> { it.totalScore }
                .thenBy { it.album.id }
        )

        val rng = Random(daySeed xor FEATURED_ALBUM_SEED_SALT)
        val hasAffinitySignal = scored.any { it.totalScore > 0.0 }
        val rediscoveryPool = scored.drop((scored.size / 2).coerceAtLeast(1))
        val isRediscoveryDay = albums.size >= 4 && (daySeed % 3L == 0L) && rediscoveryPool.isNotEmpty()

        val chosen = if (isRediscoveryDay) {
            rediscoveryPool[rng.nextInt(rediscoveryPool.size)]
        } else if (hasAffinitySignal) {
            val topPoolSize = scored.size.coerceAtMost(5)
            scored[rng.nextInt(topPoolSize)]
        } else {
            scored[rng.nextInt(scored.size)]
        }

        val headlineLabel = if (isRediscoveryDay) "Redescubra hoje" else "Destaque do dia"
        val reason = buildFeaturedReason(chosen, isRediscoveryDay)

        return FeaturedAlbumPick(
            album = chosen.album,
            headlineLabel = headlineLabel,
            reason = reason
        )
    }

    private fun buildDailyMix(
        songs: List<Song>,
        index: TasteGraphIndex,
        daySeed: Long
    ): GeneratedMix? {
        val ranked = songs.map { song ->
            val artistScore = index.artistAffinity(song.artist, song.artistId) * 2.5
            val genreScore = index.genreAffinity(song.genre) * 1.5
            val coOccurrenceScore = index.coOccurrenceScore(song.id) * 1.2
            val starredBoost = if (song.isStarred) 3.0 else 0.0
            val playBoost = ln(song.playCount.coerceAtLeast(0L).toDouble() + 1.0) * 0.6
            val skipPenalty = index.earlySkipPenalty(song.id) * 4.5
            val dailyTieBreaker = deterministicUnitValue(song.id, daySeed) * 0.15
            song to (artistScore + genreScore + coOccurrenceScore + starredBoost + playBoost + dailyTieBreaker - skipPenalty)
        }.sortedWith(
            compareByDescending<Pair<Song, Double>> { it.second }
                .thenBy { it.first.id }
        ).map { it.first }

        val spaced = applyArtistDiversitySpacing(ranked, MAX_DAILY_MIX_SONGS)
        if (spaced.isEmpty()) return null

        return GeneratedMix(
            id = "mix_daily",
            title = "Mix do Dia",
            subtitle = buildArtistListSubtitle(spaced),
            category = MixCategory.DAILY_MIX,
            coverArtId = spaced.firstNotNullOfOrNull { it.coverArtId },
            songs = spaced
        )
    }

    private fun buildRediscoveryMix(
        songs: List<Song>,
        index: TasteGraphIndex,
        daySeed: Long
    ): GeneratedMix? {
        val nonSkipped = songs.filter { index.earlySkipPenalty(it.id) <= 0.5 }
        val pool = if (nonSkipped.size >= 5) nonSkipped else songs

        val rng = Random(daySeed xor REDISCOVERY_SEED_SALT)
        val shuffleKeys = pool.associate { it.id to rng.nextDouble() }

        val hasLikedSignal = pool.any {
            index.artistAffinity(it.artist, it.artistId) > 0.0 || index.genreAffinity(it.genre) > 0.0
        }

        val ranked = pool.sortedWith(
            compareBy<Song> { it.playCount.coerceAtLeast(0L) }
                .thenByDescending { song ->
                    if (hasLikedSignal) {
                        val affinity = index.artistAffinity(song.artist, song.artistId) +
                            index.genreAffinity(song.genre)
                        if (affinity > 0.0) 1 else 0
                    } else {
                        0
                    }
                }
                .thenBy { shuffleKeys[it.id] ?: 0.0 }
                .thenBy { it.id }
        )

        val topCandidates = ranked.take(MAX_REDISCOVERY_SONGS)
        val spaced = applyArtistDiversitySpacing(topCandidates, MAX_REDISCOVERY_SONGS)
        if (spaced.isEmpty()) return null

        return GeneratedMix(
            id = "mix_rediscovery",
            title = "Esquecidos na Biblioteca",
            subtitle = "Faixas pouco ouvidas para redescobrir",
            category = MixCategory.REDISCOVERY,
            coverArtId = spaced.firstNotNullOfOrNull { it.coverArtId },
            songs = spaced
        )
    }

    private fun buildArtistFocusMix(
        songs: List<Song>,
        index: TasteGraphIndex,
        daySeed: Long
    ): GeneratedMix? {
        val songsByArtistKey = songs.groupBy { normalizeKey(it.artist) }
            .filterKeys { it.isNotBlank() }
        if (songsByArtistKey.isEmpty()) return null

        val topArtistEntry = songsByArtistKey.entries.maxWithOrNull(
            compareBy<Map.Entry<String, List<Song>>> { (_, artistSongs) ->
                val sample = artistSongs.first()
                val graphAffinity = index.artistAffinity(sample.artist, sample.artistId)
                if (graphAffinity > 0.0) {
                    1_000.0 + graphAffinity
                } else {
                    val starred = artistSongs.count { it.isStarred } * 3.0
                    val plays = artistSongs.sumOf { it.playCount.coerceAtLeast(0L) }.toDouble()
                    starred + plays + artistSongs.size * 0.5
                }
            }.thenByDescending { it.value.size }
                .thenBy { it.key }
        ) ?: return null

        val topArtistKey = topArtistEntry.key
        val primaryPool = topArtistEntry.value
        val topArtistName = primaryPool.first().artist.trim()

        val primarySongIds = primaryPool.mapTo(mutableSetOf()) { it.id }
        val topGenres = primaryPool.mapNotNull { it.genre?.let(::normalizeKey)?.takeIf(String::isNotBlank) }.toSet()

        val rankedPrimary = primaryPool.sortedWith(
            compareByDescending<Song> { song ->
                (if (song.isStarred) 3.0 else 0.0) +
                    index.coOccurrenceScore(song.id) * 1.2 +
                    ln(song.playCount.coerceAtLeast(0L).toDouble() + 1.0) * 0.5 -
                    index.earlySkipPenalty(song.id) * 4.0 +
                    deterministicUnitValue(song.id, daySeed) * 0.1
            }.thenBy { it.id }
        )

        val connectedPool = songs
            .filter { normalizeKey(it.artist) != topArtistKey }
            .mapNotNull { song ->
                val edgeConnection = index.connectionWeightToAny(song.id, primarySongIds)
                val sameGenre = song.genre?.let(::normalizeKey) in topGenres
                if (edgeConnection <= 0.0 && !sameGenre) {
                    null
                } else {
                    val score = edgeConnection * 3.0 +
                        (if (sameGenre) 1.5 else 0.0) +
                        index.artistAffinity(song.artist, song.artistId) * 0.8 +
                        (if (song.isStarred) 1.0 else 0.0) -
                        index.earlySkipPenalty(song.id) * 4.0 +
                        deterministicUnitValue(song.id, daySeed) * 0.1
                    song to score
                }
            }
            .sortedWith(
                compareByDescending<Pair<Song, Double>> { it.second }
                    .thenBy { it.first.id }
            )
            .map { it.first }

        val selected = if (connectedPool.isEmpty()) {
            rankedPrimary.take(MAX_ARTIST_FOCUS_SONGS)
        } else {
            val primaryLimit = MAX_PRIMARY_ARTIST_FOCUS_SONGS.coerceAtMost(rankedPrimary.size)
            val chosenPrimary = rankedPrimary.take(primaryLimit)
            val chosenConnected = connectedPool.take(MAX_ARTIST_FOCUS_SONGS - chosenPrimary.size)
            interleaveFocusSongs(chosenPrimary, chosenConnected)
        }

        if (selected.isEmpty()) return null

        return GeneratedMix(
            id = "mix_artist_focus",
            title = "Foco em $topArtistName",
            subtitle = "$topArtistName e faixas conectadas ao seu estilo",
            category = MixCategory.ARTIST_FOCUS,
            coverArtId = primaryPool.firstNotNullOfOrNull { it.coverArtId }
                ?: selected.firstNotNullOfOrNull { it.coverArtId },
            songs = selected
        )
    }

    /**
     * Reorders ranked tracks greedily so no two consecutive tracks share the same artist
     * whenever another artist is available in the remaining pool.
     */
    internal fun applyArtistDiversitySpacing(
        rankedSongs: List<Song>,
        maxSize: Int
    ): List<Song> {
        if (rankedSongs.isEmpty() || maxSize <= 0) return emptyList()

        val remaining = rankedSongs.toMutableList()
        val result = ArrayList<Song>(rankedSongs.size.coerceAtMost(maxSize))
        var lastArtistKey: String? = null

        while (result.size < maxSize && remaining.isNotEmpty()) {
            val nextIdx = if (lastArtistKey == null) {
                0
            } else {
                val differentArtistIdx = remaining.indexOfFirst {
                    normalizeKey(it.artist) != lastArtistKey
                }
                if (differentArtistIdx >= 0) differentArtistIdx else 0
            }
            val chosen = remaining.removeAt(nextIdx)
            result.add(chosen)
            lastArtistKey = normalizeKey(chosen.artist)
        }

        return result
    }

    private fun interleaveFocusSongs(
        primary: List<Song>,
        connected: List<Song>
    ): List<Song> {
        val result = ArrayList<Song>(primary.size + connected.size)
        var pIdx = 0
        var cIdx = 0
        while (pIdx < primary.size || cIdx < connected.size) {
            if (pIdx < primary.size) {
                result.add(primary[pIdx++])
            }
            if (cIdx < connected.size) {
                result.add(connected[cIdx++])
            }
        }
        return result
    }

    private fun buildArtistListSubtitle(songs: List<Song>): String {
        val artists = songs.map { it.artist.trim() }.filter { it.isNotBlank() }.distinct().take(3)
        return when (artists.size) {
            0 -> "Selecionado para você"
            1 -> "Com ${artists[0]}"
            2 -> "Com ${artists[0]} e ${artists[1]}"
            else -> "Com ${artists[0]}, ${artists[1]} e mais"
        }
    }

    private fun buildFeaturedReason(scored: ScoredAlbum, isRediscoveryDay: Boolean): String {
        val album = scored.album
        val genre = album.genre?.trim()?.takeIf { it.isNotBlank() }
        return if (isRediscoveryDay) {
            when {
                genre != null && scored.genreScore > 0.0 -> "Baseado no seu gosto por $genre"
                album.year != null -> "Um clássico de ${album.year} na sua biblioteca"
                else -> "Um clássico da sua biblioteca"
            }
        } else {
            when {
                scored.artistScore > 0.0 && scored.artistScore >= scored.genreScore ->
                    "Porque você ouve ${album.artist}"
                genre != null && scored.genreScore > 0.0 ->
                    "Baseado no seu gosto por $genre"
                album.isStarred ->
                    "Um dos seus álbuns favoritos"
                genre != null ->
                    "Destaque de $genre na sua biblioteca"
                else ->
                    "Um clássico da sua biblioteca"
            }
        }
    }

    private fun deterministicUnitValue(id: String, daySeed: Long): Double {
        val mixed = (id.hashCode().toLong() shl 32) xor daySeed
        return Random(mixed).nextDouble()
    }

    private data class ScoredAlbum(
        val album: Album,
        val artistScore: Double,
        val genreScore: Double,
        val totalScore: Double
    )

    private class TasteGraphIndex(
        private val artistWeights: Map<String, Double>,
        private val genreWeights: Map<String, Double>,
        private val coOccurrenceWeights: Map<String, Double>,
        private val adjacency: Map<String, Map<String, Double>>,
        private val earlySkipWeights: Map<String, Double>
    ) {
        fun artistAffinity(artist: String, artistId: String?): Double {
            val nameKey = normalizeKey(artist)
            val byName = artistWeights[nameKey] ?: 0.0
            val idKey = artistId?.let(::normalizeKey)
            val byId = if (idKey != null && idKey != nameKey) artistWeights[idKey] ?: 0.0 else 0.0
            return byName + byId
        }

        fun genreAffinity(genre: String?): Double {
            if (genre.isNullOrBlank()) return 0.0
            return genreWeights[normalizeKey(genre)] ?: 0.0
        }

        fun coOccurrenceScore(songId: String): Double = coOccurrenceWeights[songId] ?: 0.0

        fun earlySkipPenalty(songId: String): Double = earlySkipWeights[songId] ?: 0.0

        fun connectionWeightToAny(songId: String, targetSongIds: Set<String>): Double {
            val neighbors = adjacency[songId] ?: return 0.0
            var total = 0.0
            for (targetId in targetSongIds) {
                total += neighbors[targetId] ?: 0.0
            }
            return total
        }

        companion object {
            fun from(edges: List<TasteEdge>, nowMs: Long): TasteGraphIndex {
                val artists = mutableMapOf<String, Double>()
                val genres = mutableMapOf<String, Double>()
                val coOccurrence = mutableMapOf<String, Double>()
                val adjacency = mutableMapOf<String, MutableMap<String, Double>>()
                val earlySkips = mutableMapOf<String, Double>()

                for (edge in edges) {
                    val decayed = computeDecayedWeight(
                        weight = edge.weight,
                        updatedAtMs = edge.updatedAtMs,
                        nowMs = nowMs
                    )
                    if (decayed <= 0.0) continue

                    when (edge.relationType) {
                        TasteRelationType.ARTIST_AFFINITY -> {
                            val key = normalizeKey(edge.targetId)
                            artists[key] = (artists[key] ?: 0.0) + decayed
                        }
                        TasteRelationType.GENRE_AFFINITY -> {
                            val key = normalizeKey(edge.targetId)
                            genres[key] = (genres[key] ?: 0.0) + decayed
                        }
                        TasteRelationType.SONG_FOLLOWED_BY -> {
                            coOccurrence[edge.sourceId] = (coOccurrence[edge.sourceId] ?: 0.0) + decayed
                            coOccurrence[edge.targetId] = (coOccurrence[edge.targetId] ?: 0.0) + decayed
                            val outMap = adjacency.getOrPut(edge.sourceId) { mutableMapOf() }
                            outMap[edge.targetId] = (outMap[edge.targetId] ?: 0.0) + decayed
                            val inMap = adjacency.getOrPut(edge.targetId) { mutableMapOf() }
                            inMap[edge.sourceId] = (inMap[edge.sourceId] ?: 0.0) + decayed
                        }
                        TasteRelationType.EARLY_SKIP -> {
                            earlySkips[edge.targetId] = (earlySkips[edge.targetId] ?: 0.0) + decayed
                        }
                    }
                }

                return TasteGraphIndex(
                    artistWeights = artists,
                    genreWeights = genres,
                    coOccurrenceWeights = coOccurrence,
                    adjacency = adjacency,
                    earlySkipWeights = earlySkips
                )
            }
        }
    }
}
