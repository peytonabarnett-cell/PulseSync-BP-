package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.BloodPressureReadingEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BloodPressureDatabaseTest {

    @Test
    fun `insert markSynced and delete reading works cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getInstance(context)
        val dao = db.bloodPressureDao()

        val rowId = dao.upsert(
            BloodPressureReadingEntity(
                systolicMmHg = 119,
                diastolicMmHg = 77,
                pulseBpm = 68,
                fingerprintVerified = true,
                notes = "Morning rest"
            )
        )
        assertTrue(rowId > 0L)

        val latest = dao.getLatestReading()
        assertNotNull(latest)
        assertEquals(119, latest?.systolicMmHg)
        assertEquals(77, latest?.diastolicMmHg)
        assertEquals(68, latest?.pulseBpm)
        assertEquals(true, latest?.fingerprintVerified)

        dao.markSynced(rowId, "hc_record_123")
        val synced = dao.findByHealthConnectId("hc_record_123")
        assertNotNull(synced)
        assertEquals(true, synced?.syncedToHealthConnect)

        val all = dao.observeAllReadings().first()
        assertTrue(all.any { it.id == rowId })

        dao.deleteById(rowId)
        assertNull(dao.findByHealthConnectId("hc_record_123"))
    }
}
