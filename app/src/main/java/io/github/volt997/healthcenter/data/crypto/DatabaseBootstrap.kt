package io.github.volt997.healthcenter.data.crypto

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import io.github.volt997.healthcenter.data.local.HealthDatabase
import io.github.volt997.healthcenter.data.local.MedicationEntity
import io.github.volt997.healthcenter.data.local.MedicationIntakeEntity
import io.github.volt997.healthcenter.data.local.ReadingEntity
import java.io.File
import kotlinx.coroutines.runBlocking

sealed interface DatabaseState {
    data class Ready(val database: HealthDatabase) : DatabaseState
    data class Failed(val issue: DatabaseIssue, val cause: Throwable? = null) : DatabaseState
}

enum class DatabaseIssue {
    KEY_UNAVAILABLE,
    CORRUPT,
    MIGRATION_FAILED,
}

class DatabaseMigrationException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Opens, encrypts and recovers the one database.
 *
 * A plaintext 0.4.0 database is upgraded by Room first, then exported with SQLCipher into a
 * temporary file. The original is renamed aside, never deleted, until the encrypted database has
 * been opened and checked through Room. Any failure restores the plaintext file.
 */
object DatabaseBootstrap {
    const val DATABASE_NAME = "health-center.db"
    private const val PLAINTEXT_HEADER = "SQLite format 3\u0000"
    private const val ROOM_IDENTITY_QUERY = "SELECT identity_hash FROM room_master_table WHERE id = 42"

    fun open(context: Context, databaseName: String = DATABASE_NAME): DatabaseState {
        loadSqlCipher()
        val appContext = context.applicationContext
        val databaseFile = appContext.getDatabasePath(databaseName)
        val keyManager = DatabaseKeyManager(appContext)
        deleteStaleTemp(databaseFile)
        recoverInterruptedSwap(databaseFile)

        if (databaseFile.exists() && !isPlaintext(databaseFile) && !keyManager.hasStoredKey()) {
            return DatabaseState.Failed(DatabaseIssue.KEY_UNAVAILABLE)
        }

        val passphrase = try {
            keyManager.getOrCreate()
        } catch (error: Exception) {
            Log.e("DatabaseBootstrap", "Database key unavailable", error)
            return DatabaseState.Failed(DatabaseIssue.KEY_UNAVAILABLE, error)
        }

        return try {
            val database = if (databaseFile.exists() && isPlaintext(databaseFile)) {
                migratePlaintext(appContext, passphrase, databaseName)
            } else {
                HealthDatabase.create(appContext, passphrase, databaseName).also {
                    it.openHelper.writableDatabase
                }
            }
            deletePlaintextBackup(databaseFile)
            DatabaseState.Ready(database)
        } catch (error: DatabaseMigrationException) {
            Log.e("DatabaseBootstrap", "Encryption migration failed", error)
            DatabaseState.Failed(DatabaseIssue.MIGRATION_FAILED, error)
        } catch (error: Exception) {
            Log.e("DatabaseBootstrap", "Database open failed", error)
            DatabaseState.Failed(DatabaseIssue.CORRUPT, error)
        }
    }

    fun erase(
        context: Context,
        databaseName: String = DATABASE_NAME,
        deleteKey: Boolean = true,
    ) {
        val appContext = context.applicationContext
        val databaseFile = appContext.getDatabasePath(databaseName)
        listOf(
            databaseFile,
            File(databaseFile.path + "-wal"),
            File(databaseFile.path + "-shm"),
            File(databaseFile.path + ".plaintext"),
            File(databaseFile.path + ".enc"),
        ).forEach { it.delete() }
        if (deleteKey) DatabaseKeyManager(appContext).delete()
    }

    private fun migratePlaintext(
        context: Context,
        passphrase: ByteArray,
        databaseName: String = DATABASE_NAME,
    ): HealthDatabase {
        val databaseFile = context.getDatabasePath(databaseName)
        val backup = File(databaseFile.path + ".plaintext")
        val tempName = "$databaseName.enc"
        val temp = context.getDatabasePath(tempName)
        deleteDatabaseFiles(temp)
        backup.delete()

        // Room owns the 1→2→3 migrations; finish them in plaintext, then read every row.
        val plaintext = HealthDatabase.create(context, databaseName = databaseName)
        val readings: List<ReadingEntity>
        val medications: List<MedicationEntity>
        val intakes: List<MedicationIntakeEntity>
        try {
            plaintext.openHelper.writableDatabase
            readings = runBlocking { plaintext.readingDao().all() }
            medications = runBlocking { plaintext.medicationDao().allMedications() }
            intakes = runBlocking { plaintext.medicationDao().allIntakes() }
        } finally {
            plaintext.close()
        }
        deleteSidecars(databaseFile)

        // Copy the logical rows into a fresh SQLCipher database. This keeps Room's schema
        // validation and avoids relying on an attached-database export.
        val encrypted = HealthDatabase.create(context, passphrase, tempName)
        try {
            encrypted.openHelper.writableDatabase
            runBlocking {
                encrypted.withTransaction {
                    if (readings.isNotEmpty()) encrypted.readingDao().insertAll(readings)
                    medications.forEach { encrypted.medicationDao().insertMedication(it) }
                    intakes.forEach { encrypted.medicationDao().insertIntake(it) }
                }
            }
            val copied = runBlocking {
                Triple(
                    encrypted.readingDao().all().size,
                    encrypted.medicationDao().allMedications().size,
                    encrypted.medicationDao().allIntakes().size,
                )
            }
            if (copied != Triple(readings.size, medications.size, intakes.size)) {
                throw DatabaseMigrationException("Row counts changed during encryption")
            }
            encrypted.close()
        } catch (error: Exception) {
            runCatching { encrypted.close() }
            deleteDatabaseFiles(temp)
            throw DatabaseMigrationException("Could not encrypt the database", error)
        }
        deleteSidecars(temp)

        if (!databaseFile.renameTo(backup)) {
            deleteDatabaseFiles(temp)
            throw DatabaseMigrationException("Could not move the plaintext database aside")
        }
        if (!temp.renameTo(databaseFile)) {
            backup.renameTo(databaseFile)
            throw DatabaseMigrationException("Could not install the encrypted database")
        }
        deleteSidecars(databaseFile)

        val encryptedMain = try {
            HealthDatabase.create(context, passphrase, databaseName).also {
                it.openHelper.writableDatabase
            }
        } catch (error: Exception) {
            databaseFile.delete()
            backup.renameTo(databaseFile)
            throw DatabaseMigrationException("The encrypted database did not open", error)
        }
        backup.delete()
        return encryptedMain
    }

    private fun deleteDatabaseFiles(file: File) {
        file.delete()
        deleteSidecars(file)
    }

    private fun deleteSidecars(file: File) {
        File(file.path + "-wal").delete()
        File(file.path + "-shm").delete()
    }

    private fun isPlaintext(file: File): Boolean {
        if (file.length() < PLAINTEXT_HEADER.length) return false
        return file.inputStream().use { input ->
            val header = ByteArray(PLAINTEXT_HEADER.length)
            var read = 0
            while (read < header.size) {
                val count = input.read(header, read, header.size - read)
                if (count < 0) return false
                read += count
            }
            header.contentEquals(PLAINTEXT_HEADER.toByteArray(Charsets.ISO_8859_1))
        }
    }

    private fun deleteStaleTemp(databaseFile: File) {
        File(databaseFile.path + ".enc").delete()
    }

    private fun recoverInterruptedSwap(databaseFile: File) {
        val backup = File(databaseFile.path + ".plaintext")
        if (backup.exists() && !databaseFile.exists()) {
            backup.renameTo(databaseFile)
        }
    }

    private fun deletePlaintextBackup(databaseFile: File) {
        File(databaseFile.path + ".plaintext").delete()
    }

    private data class TableCounts(val readings: Int, val medications: Int, val intakes: Int)

    private fun loadSqlCipher() {
        System.loadLibrary("sqlcipher")
    }
}
