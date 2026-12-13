package com.jjswigut.eventide.map

import com.jjswigut.eventide.data.models.Station
import java.text.Normalizer
import java.util.Locale

internal fun searchStations(stations: List<Station>, query: String): List<Station> {
    val normalizedQuery = normalize(query)
    if (normalizedQuery.isBlank()) return emptyList()

    return stations.mapNotNull { station ->
        val fields = listOf(station.name, station.state, station.id).map(::normalize)
        val rank = when {
            fields.any { it == normalizedQuery } -> 0
            fields.any { it.startsWith(normalizedQuery) } -> 1
            fields.any { normalizedQuery in it } -> 2
            else -> return@mapNotNull null
        }
        rank to station
    }.sortedBy { it.first }.take(MAX_RESULTS).map { it.second }
}

private fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
    .replace(accents, "")
    .lowercase(Locale.ROOT)
    .trim()

private const val MAX_RESULTS = 40
private val accents = Regex("\\p{Mn}+")
