package com.jjswigut.eventide.repository

import com.jjswigut.eventide.network.responses.TidesResponse
import com.jjswigut.eventide.network.responses.TidesResponse.TideDTO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class TidePredictionCacheTest {
    private val now = Instant.parse("2026-12-13T12:00:00Z")

    @Test
    fun `cached predictions are isolated by station`() {
        val storage = InMemoryTideCacheStorage()
        val cache = TidePredictionCache(storage, Clock.fixed(now, ZoneId.of("UTC")))
        val response = response("2026-12-14")

        cache.save("station-a", response)

        assertNotNull(cache.get("station-a"))
        assertNull(cache.get("station-b"))
    }

    @Test
    fun `expired predictions are removed`() {
        val storage = InMemoryTideCacheStorage()
        val saveTime = Clock.fixed(now, ZoneId.of("UTC"))
        TidePredictionCache(storage, saveTime).save("station-a", response("2026-12-14"))
        val expiredAt = Clock.fixed(now.plusSeconds(24 * 60 * 60 + 1), ZoneId.of("UTC"))

        assertNull(TidePredictionCache(storage, expiredAt).get("station-a"))
        assertEquals(0, storage.keys().size)
    }

    @Test
    fun `corrupt cache entry is discarded`() {
        val storage = InMemoryTideCacheStorage()
        val cache = TidePredictionCache(storage, Clock.fixed(now, ZoneId.of("UTC")))
        cache.save("station-a", response("2026-12-14"))
        val key = storage.keys().single()
        storage.write(key, "not-json")

        assertNull(cache.get("station-a"))
        assertEquals(0, storage.keys().size)
    }

    @Test
    fun `storage is bounded to the most recent stations`() {
        val storage = InMemoryTideCacheStorage()
        val cache = TidePredictionCache(storage, Clock.fixed(now, ZoneId.of("UTC")))

        repeat(21) { cache.save("station-$it", response("2026-12-14")) }

        assertEquals(20, storage.keys().size)
        assertEquals(20, (0..20).count { cache.get("station-$it") != null })
    }

    @Test
    fun `invalid or past-only responses are not persisted`() {
        val storage = InMemoryTideCacheStorage()
        val cache = TidePredictionCache(storage, Clock.fixed(now, ZoneId.of("UTC")))

        assertNull(cache.save("error", TidesResponse(error = TidesResponse.ErrorDTO("unavailable"))))
        assertNull(cache.save("past", response("2026-12-12")))
        assertEquals(0, storage.keys().size)
    }

    @Test
    fun `adjacent station-local dates remain cacheable when phone date differs`() {
        val storage = InMemoryTideCacheStorage()
        val cache = TidePredictionCache(storage, Clock.fixed(Instant.parse("2026-12-13T02:00:00Z"), ZoneId.of("UTC")))

        assertNotNull(cache.save("station-yesterday", response("2026-12-12")))

        assertNotNull(cache.get("station-yesterday"))
        assertNull(TidePredictionCache(storage, Clock.fixed(now, ZoneId.of("UTC"))).get("station-yesterday"))
    }

    @Test
    fun `predictions older than adjacent date are rejected`() {
        val storage = InMemoryTideCacheStorage()
        val cache = TidePredictionCache(storage, Clock.fixed(now, ZoneId.of("UTC")))

        assertNull(cache.save("obsolete", response("2026-12-11")))
        assertEquals(0, storage.keys().size)
    }

    private fun response(date: String) = TidesResponse(
        predictions = listOf(TideDTO(t = "$date 06:00", type = "H", v = "1.0")),
    )
}

private class InMemoryTideCacheStorage : TideCacheStorage {
    private val values = mutableMapOf<String, String>()

    override fun read(key: String): String? = values[key]
    override fun write(key: String, value: String) {
        values[key] = value
    }
    override fun remove(key: String) {
        values.remove(key)
    }
    override fun keys(): Set<String> = values.keys.toSet()
}
