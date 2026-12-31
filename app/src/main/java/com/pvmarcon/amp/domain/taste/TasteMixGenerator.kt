package com.pvmarcon.amp.domain.taste

import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.FeaturedAlbumPick
import com.pvmarcon.amp.domain.model.FeaturedReasonKind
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
    private const val MIN_SONGS_FOR_DAILY_MIX = 3
    private const val MIN_SONGS_FOR_MULTI_MIX = 6
    private const val MIN_DISTINCT_ARTISTS_FOR_MULTI_MIX = 2
    private const val MIN_REDISCOVERY_FRESH_SONGS = 5
    private const val MIN_ARTIST_FOCUS_SONGS = 4
    private const val MAX_SONGS_PER_ARTIST_IN_MIX = 3
    private const val MIN_DISTINCT_ARTISTS_FOR_PER_ARTIST_CAP = 5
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
     * Generates up to 3 non-empty personalized mixes from the local library and taste graph,
     * deduplicating tracks across mixes and capping per-artist dominance.
     */
    fun generateMixes(
        songs: List<Song>,
        edges: List<TasteEdge>,
        nowMs: Long
    ): List<GeneratedMix> {
        if (songs.size < MIN_SONGS_FOR_DAILY_MIX) return emptyList()

        val index = TasteGraphIndex.from(edges, nowMs)
        val daySeed = nowMs / MS_PER_DAY
        val distinctArtists = songs
            .map { normalizeKey(it.artist) }
            .filter { it.isNotBlank() }
            .distinct()
            .size
        val maxPerArtist = if (distinctArtists >= MIN_DISTINCT_ARTISTS_FOR_PER_ARTIST_CAP) {
            MAX_SONGS_PER_ARTIST_IN_MIX
        } else {
            null
        }

        val usedSongIds = mutableSetOf<String>()
        val mixes = mutableListOf<GeneratedMix>()

        val dailyMix = buildDailyMix(songs, index, daySeed, maxPerArtist)
        if (dailyMix != null) {
            mixes.add(dailyMix)
            dailyMix.songs.forEach { usedSongIds.add(it.id) }
        }

        if (songs.size < MIN_SONGS_FOR_MULTI_MIX || distinctArtists < MIN_DISTINCT_ARTISTS_FOR_MULTI_MIX) {
            return mixes
        }

        val rediscoveryMix = buildRediscoveryMix(songs, index, daySeed, usedSongIds, maxPerArtist)
        if (rediscoveryMix != null) {
            mixes.add(rediscoveryMix)
            rediscoveryMix.songs.forEach { usedSongIds.add(it.id) }
        }

        val artistFocusMix = buildArtistFocusMix(songs, index, daySeed, usedSongIds, dailyMix)
        if (artistFocusMix != null) {
            mixes.add(artistFocusMix)
        }

        return mixes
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

        val headlineLabel = if (isRediscoveryDay) "Rediscover Today" else "Featured Today"
        val featuredReason = buildFeaturedReason(chosen, isRediscoveryDay)

        return FeaturedAlbumPick(
            album = chosen.album,
            headlineLabel = headlineLabel,
            reason = featuredReason.text,
            isRediscovery = isRediscoveryDay,
            reasonKind = featuredReason.kind,
            reasonArg = featuredReason.arg
        )
    }

    private fun buildDailyMix(
        songs: List<Song>,
        index: TasteGraphIndex,
        daySeed: Long,
        maxPerArtist: Int?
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

        val spaced = applyArtistDiversitySpacing(ranked, MAX_DAILY_MIX_SONGS, maxPerArtist)
        if (spaced.isEmpty()) return null

        val featuredArtists = extractFeaturedArtists(spaced)
        return GeneratedMix(
            id = "mix_daily",
            title = "Daily Mix",
            subtitle = buildArtistListSubtitle(featuredArtists),
            category = MixCategory.DAILY_MIX,
            coverArtId = spaced.firstNotNullOfOrNull { it.coverArtId },
            songs = spaced,
            featuredArtists = featuredArtists
        )
    }

    private fun buildRediscoveryMix(
        songs: List<Song>,
        index: TasteGraphIndex,
        daySeed: Long,
        usedSongIds: Set<String>,
        maxPerArtist: Int?
    ): GeneratedMix? {
        val freshSongs = songs.filterNot { it.id in usedSongIds }
        if (freshSongs.size < MIN_REDISCOVERY_FRESH_SONGS) return null

        val nonSkipped = freshSongs.filter { index.earlySkipPenalty(it.id) <= 0.5 }
        val pool = if (nonSkipped.size >= MIN_REDISCOVERY_FRESH_SONGS) nonSkipped else freshSongs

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

        val freshDistinctArtists = pool
            .map { normalizeKey(it.artist) }
            .filter { it.isNotBlank() }
            .distinct()
            .size
        val effectiveCap = if (freshDistinctArtists >= MIN_DISTINCT_ARTISTS_FOR_PER_ARTIST_CAP) {
            maxPerArtist
        } else {
            null
        }
        val spaced = applyArtistDiversitySpacing(ranked, MAX_REDISCOVERY_SONGS, effectiveCap)
        if (spaced.size < MIN_REDISCOVERY_FRESH_SONGS) return null

        return GeneratedMix(
            id = "mix_rediscovery",
            title = "Forgotten Gems",
            subtitle = "Rarely played tracks to rediscover",
            category = MixCategory.REDISCOVERY,
            coverArtId = spaced.firstNotNullOfOrNull { it.coverArtId },
            songs = spaced,
            featuredArtists = extractFeaturedArtists(spaced)
        )
    }

    private fun buildArtistFocusMix(
        songs: List<Song>,
        index: TasteGraphIndex,
        daySeed: Long,
        usedSongIds: Set<String>,
        dailyMix: GeneratedMix?
    ): GeneratedMix? {
        val songsByArtistKey = songs.groupBy { normalizeKey(it.artist) }
            .filterKeys { it.isNotBlank() }
        if (songsByArtistKey.isEmpty()) return null

        val eligibleArtists = songsByArtistKey
            .filterValues { it.size >= 2 }
            .ifEmpty { songsByArtistKey }

        val scoredArtists = eligibleArtists.entries.map { (artistKey, artistSongs) ->
            val sample = artistSongs.first()
            val graphAffinity = index.artistAffinity(sample.artist, sample.artistId)
            val score = if (graphAffinity > 0.0) {
                1_000.0 + graphAffinity
            } else {
                val starred = artistSongs.count { it.isStarred } * 3.0
                val plays = artistSongs.sumOf { it.playCount.coerceAtLeast(0L) }.toDouble()
                starred + plays + artistSongs.size * 0.5
            }
            ScoredArtistEntry(artistKey = artistKey, songs = artistSongs, score = score)
        }.sortedWith(
            compareByDescending<ScoredArtistEntry> { it.score }
                .thenByDescending { it.songs.size }
                .thenBy { it.artistKey }
        )

        val candidates = if (dailyMix != null && scoredArtists.size >= 2) {
            val top = scoredArtists.first()
            val topCountInDaily = dailyMix.songs.count { normalizeKey(it.artist) == top.artistKey }
            if (topCountInDaily >= MAX_SONGS_PER_ARTIST_IN_MIX) {
                val alternative = scoredArtists.drop(1).firstOrNull { candidate ->
                    candidate.songs.size >= 3 &&
                        candidate.score >= top.score * 0.75 &&
                        dailyMix.songs.count { normalizeKey(it.artist) == candidate.artistKey } < topCountInDaily
                }
                if (alternative != null) {
                    listOf(alternative) + scoredArtists.filterNot { it.artistKey == alternative.artistKey }
                } else {
                    scoredArtists
                }
            } else {
                scoredArtists
            }
        } else {
            scoredArtists
        }

        for (candidate in candidates) {
            val mix = buildArtistFocusForCandidate(
                candidate = candidate,
                allSongs = songs,
                index = index,
                daySeed = daySeed,
                usedSongIds = usedSongIds
            )
            if (mix != null) return mix
        }

        return null
    }

    private fun buildArtistFocusForCandidate(
        candidate: ScoredArtistEntry,
        allSongs: List<Song>,
        index: TasteGraphIndex,
        daySeed: Long,
        usedSongIds: Set<String>
    ): GeneratedMix? {
        val topArtistKey = candidate.artistKey
        val primaryPool = candidate.songs
        val topArtistName = primaryPool.first().artist.trim()

        val primarySongIds = primaryPool.mapTo(mutableSetOf()) { it.id }
        val topGenres = primaryPool.mapNotNull { it.genre?.let(::normalizeKey)?.takeIf(String::isNotBlank) }.toSet()

        val rankedPrimary = primaryPool.sortedWith(
            compareBy<Song> { it.id in usedSongIds }
                .thenByDescending { song ->
                    (if (song.isStarred) 3.0 else 0.0) +
                        index.coOccurrenceScore(song.id) * 1.2 +
                        ln(song.playCount.coerceAtLeast(0L).toDouble() + 1.0) * 0.5 -
                        index.earlySkipPenalty(song.id) * 4.0 +
                        deterministicUnitValue(song.id, daySeed) * 0.1
                }
                .thenBy { it.id }
        )

        val connectedPool = allSongs
            .filter { normalizeKey(it.artist) != topArtistKey && it.id !in usedSongIds }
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

        if (selected.size < MIN_ARTIST_FOCUS_SONGS) return null
        val overlapCount = selected.count { it.id in usedSongIds }
        if (overlapCount * 2 >= selected.size) return null

        return GeneratedMix(
            id = "mix_artist_focus",
            title = "Focus on $topArtistName",
            subtitle = "$topArtistName and tracks connected to your taste",
            category = MixCategory.ARTIST_FOCUS,
            coverArtId = primaryPool.firstNotNullOfOrNull { it.coverArtId }
                ?: selected.firstNotNullOfOrNull { it.coverArtId },
            songs = selected,
            featuredArtists = extractFeaturedArtists(selected),
            focusArtistName = topArtistName
        )
    }

    /**
     * Reorders ranked tracks greedily so no two consecutive tracks share the same artist
     * whenever another artist is available in the remaining pool, optionally enforcing a
     * per-artist track cap.
     */
    internal fun applyArtistDiversitySpacing(
        rankedSongs: List<Song>,
        maxSize: Int,
        maxPerArtist: Int? = null
    ): List<Song> {
        if (rankedSongs.isEmpty() || maxSize <= 0) return emptyList()

        val remaining = rankedSongs.toMutableList()
        val result = ArrayList<Song>(rankedSongs.size.coerceAtMost(maxSize))
        val artistCounts = mutableMapOf<String, Int>()
        var lastArtistKey: String? = null

        while (result.size < maxSize && remaining.isNotEmpty()) {
            if (maxPerArtist != null) {
                remaining.removeAll { song ->
                    val key = normalizeKey(song.artist)
                    key.isNotBlank() && (artistCounts[key] ?: 0) >= maxPerArtist
                }
                if (remaining.isEmpty()) break
            }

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
            val chosenArtistKey = normalizeKey(chosen.artist)
            lastArtistKey = chosenArtistKey
            if (chosenArtistKey.isNotBlank()) {
                artistCounts[chosenArtistKey] = (artistCounts[chosenArtistKey] ?: 0) + 1
            }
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

    private fun extractFeaturedArtists(songs: List<Song>): List<String> =
        songs.map { it.artist.trim() }.filter { it.isNotBlank() }.distinct().take(3)

    private fun buildArtistListSubtitle(artists: List<String>): String =
        when (artists.size) {
            0 -> "Picked for you"
            1 -> "Featuring ${artists[0]}"
            2 -> "Featuring ${artists[0]} and ${artists[1]}"
            else -> "Featuring ${artists[0]}, ${artists[1]} and more"
        }

    private fun buildFeaturedReason(scored: ScoredAlbum, isRediscoveryDay: Boolean): FeaturedReason {
        val album = scored.album
        val genre = album.genre?.trim()?.takeIf { it.isNotBlank() }
        return if (isRediscoveryDay) {
            when {
                genre != null && scored.genreScore > 0.0 -> FeaturedReason(
                    text = "Based on your taste for $genre",
                    kind = FeaturedReasonKind.GENRE_AFFINITY,
                    arg = genre
                )
                album.year != null -> FeaturedReason(
                    text = "A ${album.year} classic in your library",
                    kind = FeaturedReasonKind.YEAR_CLASSIC,
                    arg = album.year.toString()
                )
                else -> FeaturedReason(
                    text = "A classic from your library",
                    kind = FeaturedReasonKind.LIBRARY_CLASSIC,
                    arg = null
                )
            }
        } else {
            when {
                scored.artistScore > 0.0 && scored.artistScore >= scored.genreScore -> FeaturedReason(
                    text = "Because you listen to ${album.artist}",
                    kind = FeaturedReasonKind.ARTIST_AFFINITY,
                    arg = album.artist
                )
                genre != null && scored.genreScore > 0.0 -> FeaturedReason(
                    text = "Based on your taste for $genre",
                    kind = FeaturedReasonKind.GENRE_AFFINITY,
                    arg = genre
                )
                album.isStarred -> FeaturedReason(
                    text = "One of your favorite albums",
                    kind = FeaturedReasonKind.STARRED_ALBUM,
                    arg = null
                )
                genre != null -> FeaturedReason(
                    text = "$genre highlight in your library",
                    kind = FeaturedReasonKind.GENRE_HIGHLIGHT,
                    arg = genre
                )
                else -> FeaturedReason(
                    text = "A classic from your library",
                    kind = FeaturedReasonKind.LIBRARY_CLASSIC,
                    arg = null
                )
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

    private data class ScoredArtistEntry(
        val artistKey: String,
        val songs: List<Song>,
        val score: Double
    )

    private data class FeaturedReason(
        val text: String,
        val kind: FeaturedReasonKind,
        val arg: String?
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
