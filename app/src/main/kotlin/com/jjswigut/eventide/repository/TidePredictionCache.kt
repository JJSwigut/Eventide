package com.jjswigut.eventide.repository

import android.content.Context
import android.content.SharedPreferences
import com.jjswigut.eventide.network.responses.TidesResponse
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

internal class TidePredictionCache(
    private val storage: TideCacheStorage,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    constructor(context: Context, clock: Clock = Clock.systemDefaultZone()) : this(
        SharedPreferencesTideCacheStorage(
            context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE),
        ),
        clock,
    )

    @Synchronized
    fun save(stationId: String, response: TidesResponse): Instant? {
        val now = Instant.now(clock)
        if (!response.isValidForCache(now)) return null

        val key = stationKey(stationId)
        val serialized = json.encodeToString(CachedTides.serializer(), CachedTides(now.toEpochMilli(), response))
        if (serialized.length > MAX_ENTRY_CHARACTERS) return null
        storage.write(key, serialized)
        val entries = storage.keys()
            .filter { it.startsWith(STATION_KEY_PREFIX) }
            .mapNotNull { storedKey ->
                val value = storage.read(storedKey) ?: return@mapNotNull null
                val cached = runCatching { json.decodeFromString(CachedTides.serializer(), value) }.getOrNull()
                if (cached == null) {
                    storage.remove(storedKey)
                    null
                } else {
                    storedKey to cached.cachedAtEpochMillis
                }
            }
            .sortedByDescending { it.second }
        entries.drop(MAX_STATIONS).forEach { (storedKey, _) -> storage.remove(storedKey) }
        return now
    }

    @Synchronized
    fun get(stationId: String): CachedTidePredictions? {
        val key = stationKey(stationId)
        val value = storage.read(key) ?: return null
        val cached = runCatching { json.decodeFromString(CachedTides.serializer(), value) }
            .getOrElse {
                storage.remove(key)
                return null
            }
        val cachedAt = Instant.ofEpochMilli(cached.cachedAtEpochMillis)
        val age = Instant.now(clock).toEpochMilli() - cached.cachedAtEpochMillis
        if (age !in 0..CACHE_TTL_MILLIS || !cached.response.isValidForCache(clock.instant())) {
            storage.remove(key)
            return null
        }
        return CachedTidePredictions(cached.response, cachedAt)
    }

    private fun stationKey(stationId: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(stationId.toByteArray(Charsets.UTF_8))
        val hash = digest.joinToString("") { "%02x".format(Locale.US, it.toInt() and 0xff) }
        return "$STATION_KEY_PREFIX$hash"
    }

    private companion object {
        const val PREFERENCES_NAME = "noaa_tide_prediction_cache"
        const val STATION_KEY_PREFIX = "station_"
        const val MAX_STATIONS = 20
        const val MAX_ENTRY_CHARACTERS = 512 * 1024
        const val CACHE_TTL_MILLIS = 24 * 60 * 60 * 1000L
        val json = Json { ignoreUnknownKeys = true }
    }
}

internal data class CachedTidePredictions(
    val response: TidesResponse,
    val cachedAt: Instant,
)

@Serializable
private data class CachedTides(
    val cachedAtEpochMillis: Long,
    val response: TidesResponse,
)

// NOAA station dates have no offset here. Discard a day only once it has ended worldwide.
internal fun Instant.earliestStationDate() = atOffset(ZoneOffset.ofHours(-12)).toLocalDate()

private fun TidesResponse.isValidForCache(now: Instant): Boolean =
    error == null && predictions.isNotEmpty() &&
        predictions.all { it.type in setOf("H", "L") && it.v.toDoubleOrNull()?.isFinite() == true } &&
        toListOfTideDays().any { day ->
            day.dateValue?.let { !it.isBefore(now.earliestStationDate()) } == true
        }

internal interface TideCacheStorage {
    fun read(key: String): String?
    fun write(key: String, value: String)
    fun remove(key: String)
    fun keys(): Set<String>
}

private class SharedPreferencesTideCacheStorage(
    private val preferences: SharedPreferences,
) : TideCacheStorage {
    override fun read(key: String): String? = preferences.getString(key, null)

    override fun write(key: String, value: String) {
        preferences.edit().putString(key, value).apply()
    }

    override fun remove(key: String) {
        preferences.edit().remove(key).apply()
    }

    override fun keys(): Set<String> = preferences.all.keys
}
