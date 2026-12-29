package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.local.db.TasteDao
import com.pvmarcon.amp.data.local.db.TasteEdgeEntity
import com.pvmarcon.amp.data.local.db.toDomain
import com.pvmarcon.amp.data.local.prefs.UserPreferencesStore
import com.pvmarcon.amp.domain.model.FeaturedAlbumPick
import com.pvmarcon.amp.domain.model.GeneratedMix
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.TasteRelationType
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.TasteRepository
import com.pvmarcon.amp.domain.taste.TasteMixGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TasteRepositoryImpl @Inject constructor(
    private val tasteDao: TasteDao,
    private val libraryRepository: LibraryRepository,
    @Suppress("unused") private val userPreferencesStore: UserPreferencesStore
) : TasteRepository {

    override fun observeGeneratedMixes(): Flow<List<GeneratedMix>> {
        return combine(
            libraryRepository.observeSongs(),
            tasteDao.observeAll()
        ) { songs, edgeEntities ->
            val edges = edgeEntities.mapNotNull { it.toDomain() }
            TasteMixGenerator.generateMixes(
                songs = songs,
                edges = edges,
                nowMs = System.currentTimeMillis()
            )
        }.flowOn(Dispatchers.Default)
    }

    override fun observeFeaturedAlbum(): Flow<FeaturedAlbumPick?> {
        return combine(
            libraryRepository.observeAlbums(),
            tasteDao.observeAll()
        ) { albums, edgeEntities ->
            val edges = edgeEntities.mapNotNull { it.toDomain() }
            TasteMixGenerator.pickFeaturedAlbum(
                albums = albums,
                edges = edges,
                nowMs = System.currentTimeMillis()
            )
        }.flowOn(Dispatchers.Default)
    }

    override suspend fun recordSongPlayed(song: Song, previousSongId: String?) {
        withContext(Dispatchers.IO) {
            val nowMs = System.currentTimeMillis()

            val artistKey = TasteMixGenerator.normalizeKey(song.artist)
            if (artistKey.isNotBlank()) {
                adjustEdgeWeight(
                    sourceId = TasteMixGenerator.USER_NODE_ID,
                    targetId = artistKey,
                    relationType = TasteRelationType.ARTIST_AFFINITY,
                    delta = PLAY_ARTIST_DELTA,
                    nowMs = nowMs
                )
            }

            val genreKey = song.genre?.let(TasteMixGenerator::normalizeKey).orEmpty()
            if (genreKey.isNotBlank()) {
                adjustEdgeWeight(
                    sourceId = TasteMixGenerator.USER_NODE_ID,
                    targetId = genreKey,
                    relationType = TasteRelationType.GENRE_AFFINITY,
                    delta = PLAY_GENRE_DELTA,
                    nowMs = nowMs
                )
            }

            if (!previousSongId.isNullOrBlank() && previousSongId != song.id) {
                adjustEdgeWeight(
                    sourceId = previousSongId,
                    targetId = song.id,
                    relationType = TasteRelationType.SONG_FOLLOWED_BY,
                    delta = FOLLOWED_BY_DELTA,
                    nowMs = nowMs
                )
            }
        }
    }

    override suspend fun recordEarlySkip(song: Song) {
        withContext(Dispatchers.IO) {
            val nowMs = System.currentTimeMillis()
            adjustEdgeWeight(
                sourceId = TasteMixGenerator.USER_NODE_ID,
                targetId = song.id,
                relationType = TasteRelationType.EARLY_SKIP,
                delta = EARLY_SKIP_DELTA,
                nowMs = nowMs
            )
        }
    }

    override suspend fun recordSongStarred(song: Song, starred: Boolean) {
        withContext(Dispatchers.IO) {
            val artistKey = TasteMixGenerator.normalizeKey(song.artist)
            if (artistKey.isBlank()) return@withContext
            val nowMs = System.currentTimeMillis()
            val delta = if (starred) STAR_ARTIST_BOOST else -UNSTAR_ARTIST_DECAY
            adjustEdgeWeight(
                sourceId = TasteMixGenerator.USER_NODE_ID,
                targetId = artistKey,
                relationType = TasteRelationType.ARTIST_AFFINITY,
                delta = delta,
                nowMs = nowMs
            )
        }
    }

    private suspend fun adjustEdgeWeight(
        sourceId: String,
        targetId: String,
        relationType: TasteRelationType,
        delta: Double,
        nowMs: Long
    ) {
        val existing = tasteDao.getEdge(
            sourceId = sourceId,
            targetId = targetId,
            relationType = relationType.name
        )
        val decayedExisting = if (existing != null) {
            TasteMixGenerator.computeDecayedWeight(
                weight = existing.weight,
                updatedAtMs = existing.updatedAtMs,
                nowMs = nowMs
            )
        } else {
            0.0
        }
        val nextWeight = (decayedExisting + delta).coerceAtLeast(0.0)
        tasteDao.upsert(
            TasteEdgeEntity(
                sourceId = sourceId,
                targetId = targetId,
                relationType = relationType.name,
                weight = nextWeight,
                updatedAtMs = nowMs
            )
        )
    }

    private companion object {
        const val PLAY_ARTIST_DELTA = 1.0
        const val PLAY_GENRE_DELTA = 0.8
        const val FOLLOWED_BY_DELTA = 1.0
        const val EARLY_SKIP_DELTA = 1.0
        const val STAR_ARTIST_BOOST = 2.5
        const val UNSTAR_ARTIST_DECAY = 1.0
    }
}
