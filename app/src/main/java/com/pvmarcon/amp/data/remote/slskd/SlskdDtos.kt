package com.pvmarcon.amp.data.remote.slskd

import kotlinx.serialization.Serializable

@Serializable
data class SlskdVersionDto(
    val full: String? = null,
    val current: String? = null
)

@Serializable
data class SlskdApplicationDto(
    val version: SlskdVersionDto? = null,
    val server: SlskdServerStateDto? = null
)

@Serializable
data class SlskdServerStateDto(
    val state: String = "",
    val isConnected: Boolean = false,
    val isLoggedIn: Boolean = false
)

@Serializable
data class SlskdCreateSearchRequest(
    val searchText: String,
    val searchTimeout: Int = 10_000,
    val filterResponses: Boolean = true,
    val maximumPeerQueueLength: Int = 1_000_000,
    val minimumPeerUploadSpeed: Int = 0,
    val minimumResponseFileCount: Int = 1,
    val responseLimit: Int = 100
)

@Serializable
data class SlskdSearchDto(
    val id: String = "",
    val searchText: String = "",
    val state: String = "",
    val isComplete: Boolean = false,
    val responseCount: Int = 0,
    val fileCount: Int = 0,
    val responses: List<SlskdSearchResponseDto> = emptyList()
)

@Serializable
data class SlskdSearchResponseDto(
    val username: String = "",
    val hasFreeUploadSlot: Boolean = false,
    val queueLength: Int = 0,
    val uploadSpeed: Long = 0L,
    val fileCount: Int = 0,
    val files: List<SlskdFileDto> = emptyList()
)

@Serializable
data class SlskdFileDto(
    val filename: String = "",
    val size: Long = 0L,
    val bitRate: Int? = null,
    val bitDepth: Int? = null,
    val sampleRate: Int? = null,
    val length: Int? = null,
    val isLocked: Boolean = false
)

@Serializable
data class SlskdEnqueueFileRequest(
    val filename: String,
    val size: Long
)

@Serializable
data class SlskdUserTransfersDto(
    val username: String = "",
    val directories: List<SlskdDirectoryTransfersDto> = emptyList()
)

@Serializable
data class SlskdDirectoryTransfersDto(
    val directory: String = "",
    val fileCount: Int = 0,
    val files: List<SlskdTransferFileDto> = emptyList()
)

@Serializable
data class SlskdTransferFileDto(
    val id: String = "",
    val username: String = "",
    val filename: String = "",
    val size: Long = 0L,
    val state: String = "",
    val bytesTransferred: Long = 0L,
    val percentComplete: Double = 0.0,
    val averageSpeed: Double = 0.0
)
