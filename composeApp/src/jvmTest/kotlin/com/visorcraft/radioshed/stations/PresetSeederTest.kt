package com.visorcraft.radioshed.stations

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.visorcraft.radioshed.data.FolderRepository
import com.visorcraft.radioshed.data.StationRepository
import com.visorcraft.radioshed.db.RadioShedDatabase
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Presets are inserted only after a folder exists, and a second call
 * does not duplicate them. That is the skip-tour then scan-later path:
 * the first seed sees no library and must be safe to retry.
 */
class PresetSeederTest {
    private lateinit var driver: JdbcSqliteDriver
    private lateinit var stations: StationRepository
    private lateinit var seeder: PresetSeeder

    @BeforeTest
    fun setUp() {
        driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RadioShedDatabase.Schema.create(driver)
        val db = RadioShedDatabase(driver)
        stations = StationRepository(db)
        seeder = PresetSeeder(stations, FolderRepository(db))
    }

    @AfterTest
    fun tearDown() {
        driver.close()
    }

    @Test
    fun seedWaitsForAFolderThenInsertsEachBuiltInOnce() = runTest {
        assertEquals(PresetSeeder.SeedResult.NoLibraryYet, seeder.seedIfEmpty())
        assertEquals(0L, stations.count())

        FolderRepository(RadioShedDatabase(driver)).insert(
            displayName = "Music",
            uri = "/storage/emulated/0/Music",
        )

        val seeded = seeder.seedIfEmpty()
        assertIs<PresetSeeder.SeedResult.Seeded>(seeded)
        assertEquals(DefaultPresets.size.toLong(), stations.count())
        assertEquals(DefaultPresets.map { it.name }.toSet(), stations.list().map { it.name }.toSet())

        assertEquals(PresetSeeder.SeedResult.AlreadyHasStations, seeder.seedIfEmpty())
        assertEquals(DefaultPresets.size.toLong(), stations.count())
    }
}
