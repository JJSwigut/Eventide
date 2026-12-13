package com.jjswigut.eventide.map

import com.google.android.gms.maps.model.LatLng
import com.jjswigut.eventide.data.models.Station
import org.junit.Assert.assertEquals
import org.junit.Test

class StationSearchTest {
    @Test
    fun `search matches names state and station id ignoring case and accents`() {
        val stations = listOf(
            station("x1", "Café Pier", "Rhode Island"),
            station("abc-2", "Harbor", "Maine"),
            station("x3", "Bay", "California"),
        )

        assertEquals(listOf("x1"), searchStations(stations, "cafe").map { it.id })
        assertEquals(listOf("abc-2"), searchStations(stations, "MAI").map { it.id })
        assertEquals(listOf("abc-2"), searchStations(stations, "ABC-2").map { it.id })
    }

    @Test
    fun `exact and prefix matches precede substring matches and results cap at forty`() {
        val stations = listOf(
            station("1", "Harbor Inner", "X"),
            station("2", "Harbor", "X"),
            station("3", "Outer Harbor", "X"),
        ) + (4..50).map { station("$it", "Outer Harbor $it", "X") }

        val results = searchStations(stations, "harbor")
        assertEquals(40, results.size)
        assertEquals("2", results.first().id)
        assertEquals("1", results[1].id)
        assertEquals("3", results[2].id)
    }

    @Test
    fun `blank queries return no results`() {
        assertEquals(emptyList<Station>(), searchStations(listOf(station("1", "Harbor", "X")), "  "))
    }

    private fun station(id: String, name: String, state: String) = Station(
        id = id,
        latLng = LatLng(0.0, 0.0),
        name = name,
        state = state,
    )
}
