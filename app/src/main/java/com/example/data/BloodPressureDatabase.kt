package com.example.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

interface BloodPressureDao {
    fun observeAllReadings(): Flow<List<BloodPressureReadingEntity>>
    suspend fun getLatestReading(): BloodPressureReadingEntity?
    suspend fun getUnsyncedReadings(): List<BloodPressureReadingEntity>
    suspend fun findByHealthConnectId(hcId: String): BloodPressureReadingEntity?
    suspend fun findByClientRecordId(clientId: String): BloodPressureReadingEntity?
    suspend fun upsert(reading: BloodPressureReadingEntity): Long
    suspend fun markSynced(id: Long, hcId: String?)
    suspend fun deleteById(id: Long)
}

class AppDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION),
    BloodPressureDao {

    private val changeCounter = MutableStateFlow(0L)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_READINGS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                clientRecordId TEXT NOT NULL,
                timestampMillis INTEGER NOT NULL,
                systolicMmHg INTEGER NOT NULL,
                diastolicMmHg INTEGER NOT NULL,
                pulseBpm INTEGER,
                hrvMs INTEGER,
                bodyPosition INTEGER NOT NULL,
                measurementLocation INTEGER NOT NULL,
                sourceLabel TEXT NOT NULL,
                fingerprintVerified INTEGER NOT NULL,
                notes TEXT NOT NULL,
                syncedToHealthConnect INTEGER NOT NULL,
                healthConnectRecordId TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_client_record_id ON $TABLE_READINGS(clientRecordId)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Initial schema version 1
    }

    fun bloodPressureDao(): BloodPressureDao = this

    override fun observeAllReadings(): Flow<List<BloodPressureReadingEntity>> {
        return changeCounter.map {
            withContext(Dispatchers.IO) {
                queryReadings(orderBy = "timestampMillis DESC")
            }
        }
    }

    override suspend fun getLatestReading(): BloodPressureReadingEntity? =
        withContext(Dispatchers.IO) {
            queryReadings(orderBy = "timestampMillis DESC", limit = "1").firstOrNull()
        }

    override suspend fun getUnsyncedReadings(): List<BloodPressureReadingEntity> =
        withContext(Dispatchers.IO) {
            queryReadings(
                selection = "syncedToHealthConnect = ?",
                selectionArgs = arrayOf("0"),
                orderBy = "timestampMillis ASC"
            )
        }

    override suspend fun findByHealthConnectId(hcId: String): BloodPressureReadingEntity? =
        withContext(Dispatchers.IO) {
            queryReadings(
                selection = "healthConnectRecordId = ?",
                selectionArgs = arrayOf(hcId),
                limit = "1"
            ).firstOrNull()
        }

    override suspend fun findByClientRecordId(clientId: String): BloodPressureReadingEntity? =
        withContext(Dispatchers.IO) {
            queryReadings(
                selection = "clientRecordId = ?",
                selectionArgs = arrayOf(clientId),
                limit = "1"
            ).firstOrNull()
        }

    override suspend fun upsert(reading: BloodPressureReadingEntity): Long =
        withContext(Dispatchers.IO) {
            val values = ContentValues().apply {
                if (reading.id > 0L) {
                    put("id", reading.id)
                }
                put("clientRecordId", reading.clientRecordId)
                put("timestampMillis", reading.timestampMillis)
                put("systolicMmHg", reading.systolicMmHg)
                put("diastolicMmHg", reading.diastolicMmHg)
                if (reading.pulseBpm != null) put("pulseBpm", reading.pulseBpm) else putNull("pulseBpm")
                if (reading.hrvMs != null) put("hrvMs", reading.hrvMs) else putNull("hrvMs")
                put("bodyPosition", reading.bodyPosition)
                put("measurementLocation", reading.measurementLocation)
                put("sourceLabel", reading.sourceLabel)
                put("fingerprintVerified", if (reading.fingerprintVerified) 1 else 0)
                put("notes", reading.notes)
                put("syncedToHealthConnect", if (reading.syncedToHealthConnect) 1 else 0)
                if (reading.healthConnectRecordId != null) {
                    put("healthConnectRecordId", reading.healthConnectRecordId)
                } else {
                    putNull("healthConnectRecordId")
                }
            }
            val rowId = writableDatabase.insertWithOnConflict(
                TABLE_READINGS,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )
            notifyChanged()
            rowId
        }

    override suspend fun markSynced(id: Long, hcId: String?) =
        withContext(Dispatchers.IO) {
            val values = ContentValues().apply {
                put("syncedToHealthConnect", 1)
                if (hcId != null) put("healthConnectRecordId", hcId) else putNull("healthConnectRecordId")
            }
            writableDatabase.update(
                TABLE_READINGS,
                values,
                "id = ?",
                arrayOf(id.toString())
            )
            notifyChanged()
        }

    override suspend fun deleteById(id: Long) =
        withContext(Dispatchers.IO) {
            writableDatabase.delete(
                TABLE_READINGS,
                "id = ?",
                arrayOf(id.toString())
            )
            notifyChanged()
        }

    private fun notifyChanged() {
        changeCounter.value = changeCounter.value + 1L
    }

    private fun queryReadings(
        selection: String? = null,
        selectionArgs: Array<String>? = null,
        orderBy: String? = null,
        limit: String? = null
    ): List<BloodPressureReadingEntity> {
        val list = mutableListOf<BloodPressureReadingEntity>()
        readableDatabase.query(
            TABLE_READINGS,
            null,
            selection,
            selectionArgs,
            null,
            null,
            orderBy,
            limit
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursor.toReading())
            }
        }
        return list
    }

    private fun Cursor.toReading(): BloodPressureReadingEntity {
        val pulseIdx = getColumnIndexOrThrow("pulseBpm")
        val hrvIdx = getColumnIndexOrThrow("hrvMs")
        val hcIdIdx = getColumnIndexOrThrow("healthConnectRecordId")
        return BloodPressureReadingEntity(
            id = getLong(getColumnIndexOrThrow("id")),
            clientRecordId = getString(getColumnIndexOrThrow("clientRecordId")),
            timestampMillis = getLong(getColumnIndexOrThrow("timestampMillis")),
            systolicMmHg = getInt(getColumnIndexOrThrow("systolicMmHg")),
            diastolicMmHg = getInt(getColumnIndexOrThrow("diastolicMmHg")),
            pulseBpm = if (isNull(pulseIdx)) null else getInt(pulseIdx),
            hrvMs = if (isNull(hrvIdx)) null else getInt(hrvIdx),
            bodyPosition = getInt(getColumnIndexOrThrow("bodyPosition")),
            measurementLocation = getInt(getColumnIndexOrThrow("measurementLocation")),
            sourceLabel = getString(getColumnIndexOrThrow("sourceLabel")),
            fingerprintVerified = getInt(getColumnIndexOrThrow("fingerprintVerified")) == 1,
            notes = getString(getColumnIndexOrThrow("notes")),
            syncedToHealthConnect = getInt(getColumnIndexOrThrow("syncedToHealthConnect")) == 1,
            healthConnectRecordId = if (isNull(hcIdIdx)) null else getString(hcIdIdx)
        )
    }

    companion object {
        private const val DB_NAME = "pulsesync_bp.db"
        private const val DB_VERSION = 1
        private const val TABLE_READINGS = "bp_readings"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppDatabase(context).also { INSTANCE = it }
            }
        }
    }
}
