package com.example.spotconnect.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The spots table only keeps the last day of meetings. */
@RunWith(AndroidJUnit4::class)
class MetSpotDaoTest {
    @Test
    fun deletingOlderThanKeepsOnlyTheLastDay() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = Room.inMemoryDatabaseBuilder(context, SpotLocationDatabase::class.java).build()
            try {
                val dao = db.metSpotDao()
                dao.save(spot("old", time = 1_000L))
                dao.save(spot("new", time = 2_000L))

                dao.deleteOlderThan(cutoff = 1_500L)

                val kept = dao.watchSpots(OWNER).first().map { spot -> spot.encounterId }
                assertEquals(listOf("new"), kept)
            } finally {
                db.close()
            }
        }

    private fun spot(
        id: String,
        time: Long,
    ) = MetSpot(
        encounterId = id,
        ownerId = OWNER,
        otherUserId = "them",
        latitude = 45.5,
        longitude = -73.6,
        time = time,
    )

    private companion object {
        const val OWNER = "me"
    }
}
