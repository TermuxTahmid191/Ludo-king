package com.example.data

data class RemoteKeyConfig(
    val key: String,
    val hours: Int,
)

enum class ConfigSyncStatus {
    SYNCING,
    SYNCED,
    OFFLINE_CACHED,
}
