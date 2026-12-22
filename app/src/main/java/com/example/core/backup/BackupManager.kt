package com.example.core.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import com.example.core.database.RentLedgerDatabase
import com.example.domain.model.BackupHistoryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class BackupEnvelope(
    val formatVersion: Int,
    val schemaVersion: Int,
    val createdAt: Long,
    val saltBase64: String,
    val ivBase64: String,
    val payloadSha256: String,
    val cipherTextBase64: String
)

@Serializable
data class BackupManifest(
    val appId: String,
    val formatVersion: Int,
    val schemaVersion: Int,
    val createdAt: Long,
    val attachmentCount: Int
)

class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

class BackupManager(
    private val context: Context,
    private val databaseProvider: () -> RentLedgerDatabase,
    private val databaseReopener: () -> Unit
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val random = SecureRandom()

    suspend fun createEncryptedBackup(
        outputStream: OutputStream,
        password: String,
        fileName: String
    ): BackupHistoryItem = withContext(Dispatchers.IO) {
        if (password.length < 6) {
            throw BackupException("Backup password must be at least 6 characters")
        }
        val db = databaseProvider()
        // Flush WAL into main SQLite file before reading
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }

        val dbFile = context.getDatabasePath(RentLedgerDatabase.DATABASE_NAME)
        if (!dbFile.exists()) {
            throw BackupException("Database file not found")
        }

        val attachmentRoot = File(context.filesDir, "attachments")
        val receiptsRoot = File(context.filesDir, "receipts")
        val now = System.currentTimeMillis()

        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                // 1. Database file
                zos.putNextEntry(ZipEntry("rentledger.db"))
                dbFile.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()

                // 2. Attachments & receipts
                var attCount = 0
                attCount += writeDirToZip(zos, attachmentRoot, "attachments")
                attCount += writeDirToZip(zos, receiptsRoot, "receipts")

                // 3. Manifest
                val manifest = BackupManifest(
                    appId = context.packageName,
                    formatVersion = CURRENT_FORMAT_VERSION,
                    schemaVersion = CURRENT_SCHEMA_VERSION,
                    createdAt = now,
                    attachmentCount = attCount
                )
                zos.putNextEntry(ZipEntry("manifest.json"))
                zos.write(json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            baos.toByteArray()
        }

        val checksum = sha256Hex(zipBytes)
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val key = deriveAesKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        }
        val cipherBytes = cipher.doFinal(zipBytes)

        val envelope = BackupEnvelope(
            formatVersion = CURRENT_FORMAT_VERSION,
            schemaVersion = CURRENT_SCHEMA_VERSION,
            createdAt = now,
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            payloadSha256 = checksum,
            cipherTextBase64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        )
        val envelopeBytes = MAGIC_HEADER.toByteArray(Charsets.US_ASCII) +
            json.encodeToString(envelope).toByteArray(Charsets.UTF_8)

        outputStream.write(envelopeBytes)
        outputStream.flush()

        BackupHistoryItem(
            id = UUID.randomUUID().toString(),
            fileName = fileName,
            formatVersion = CURRENT_FORMAT_VERSION,
            schemaVersion = CURRENT_SCHEMA_VERSION,
            checksumSha256 = checksum,
            sizeBytes = envelopeBytes.size.toLong(),
            operationType = "EXPORT",
            status = "VERIFIED",
            createdAt = now
        )
    }

    suspend fun restoreEncryptedBackup(
        inputStream: InputStream,
        password: String,
        fileName: String
    ): BackupHistoryItem = withContext(Dispatchers.IO) {
        if (password.isBlank()) throw BackupException("Password is required to decrypt backup")

        val rawBytes = readBytesBounded(inputStream, MAX_BACKUP_FILE_BYTES)
        val magicBytes = MAGIC_HEADER.toByteArray(Charsets.US_ASCII)
        if (rawBytes.size <= magicBytes.size ||
            !rawBytes.copyOfRange(0, magicBytes.size).contentEquals(magicBytes)
        ) {
            throw BackupException("Invalid .rledger backup file header")
        }

        val jsonText = String(rawBytes, magicBytes.size, rawBytes.size - magicBytes.size, Charsets.UTF_8)
        val envelope = try {
            json.decodeFromString<BackupEnvelope>(jsonText)
        } catch (e: Exception) {
            throw BackupException("Corrupted backup metadata", e)
        }

        if (envelope.formatVersion > CURRENT_FORMAT_VERSION) {
            throw BackupException("Unsupported backup format version ${envelope.formatVersion}")
        }
        if (envelope.schemaVersion > CURRENT_SCHEMA_VERSION) {
            throw BackupException("Backup was created by a newer database schema (${envelope.schemaVersion})")
        }

        val salt = Base64.decode(envelope.saltBase64, Base64.NO_WRAP)
        val iv = Base64.decode(envelope.ivBase64, Base64.NO_WRAP)
        val cipherBytes = Base64.decode(envelope.cipherTextBase64, Base64.NO_WRAP)
        val key = deriveAesKey(password, salt)

        val plainZip = try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            }
            cipher.doFinal(cipherBytes)
        } catch (e: AEADBadTagException) {
            throw BackupException("Incorrect backup password or tampered file", e)
        } catch (e: Exception) {
            throw BackupException("Failed to decrypt backup", e)
        }

        val actualChecksum = sha256Hex(plainZip)
        if (!actualChecksum.equals(envelope.payloadSha256, ignoreCase = true)) {
            throw BackupException("Backup checksum verification failed")
        }

        // Stage extracted contents in temp dir before touching live DB
        val stagingDir = File(context.cacheDir, "restore_stage_${System.currentTimeMillis()}").apply {
            mkdirs()
        }
        val preRestoreDir = File(context.filesDir, "pre_restore").apply { mkdirs() }
        val preRestoreFile = File(preRestoreDir, "pre_restore_${System.currentTimeMillis()}.db")

        try {
            var stagedDb: File? = null
            var manifestFound = false
            var entryCount = 0
            var totalExtractedBytes = 0L
            ZipInputStream(ByteArrayInputStream(plainZip)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > MAX_ZIP_ENTRIES) {
                        throw BackupException("Backup archive contains too many entries")
                    }
                    if (!entry.isDirectory) {
                        val outFile = File(stagingDir, entry.name)
                        val canonicalStage = stagingDir.canonicalPath + File.separator
                        if (!outFile.canonicalPath.startsWith(canonicalStage)) {
                            throw BackupException("Unsafe path in backup archive: ${entry.name}")
                        }
                        outFile.parentFile?.mkdirs()
                        outFile.outputStream().use { out ->
                            val buffer = ByteArray(8 * 1024)
                            while (true) {
                                val read = zis.read(buffer)
                                if (read <= 0) break
                                totalExtractedBytes += read
                                if (totalExtractedBytes > MAX_EXTRACTED_BYTES) {
                                    throw BackupException("Backup archive exceeds safe extraction size limit")
                                }
                                out.write(buffer, 0, read)
                            }
                        }
                        if (entry.name == "rentledger.db") stagedDb = outFile
                        if (entry.name == "manifest.json") manifestFound = true
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val validDb = stagedDb ?: throw BackupException("Backup archive missing database payload")
            if (!manifestFound) throw BackupException("Backup archive missing manifest")
            verifySqliteDatabase(validDb)

            // Create pre-restore safety snapshot of current live DB
            val currentDb = databaseProvider()
            currentDb.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
            val liveDbFile = context.getDatabasePath(RentLedgerDatabase.DATABASE_NAME)
            if (liveDbFile.exists()) {
                liveDbFile.copyTo(preRestoreFile, overwrite = true)
            }

            currentDb.close()
            try {
                // Remove WAL/SHM sidecars before swapping
                File("${liveDbFile.path}-wal").delete()
                File("${liveDbFile.path}-shm").delete()
                liveDbFile.parentFile?.mkdirs()
                validDb.copyTo(liveDbFile, overwrite = true)

                val stagedAttachments = File(stagingDir, "attachments")
                if (stagedAttachments.exists()) {
                    val target = File(context.filesDir, "attachments")
                    target.deleteRecursively()
                    stagedAttachments.copyRecursively(target, overwrite = true)
                }
                val stagedReceipts = File(stagingDir, "receipts")
                if (stagedReceipts.exists()) {
                    val target = File(context.filesDir, "receipts")
                    target.deleteRecursively()
                    stagedReceipts.copyRecursively(target, overwrite = true)
                }
                databaseReopener()
            } catch (swapError: Exception) {
                if (preRestoreFile.exists()) {
                    preRestoreFile.copyTo(liveDbFile, overwrite = true)
                }
                databaseReopener()
                throw BackupException("Restore failed and rolled back safely: ${swapError.message}", swapError)
            }

            BackupHistoryItem(
                id = UUID.randomUUID().toString(),
                fileName = fileName,
                formatVersion = envelope.formatVersion,
                schemaVersion = envelope.schemaVersion,
                checksumSha256 = actualChecksum,
                sizeBytes = rawBytes.size.toLong(),
                operationType = "RESTORE",
                status = "VERIFIED",
                createdAt = System.currentTimeMillis()
            )
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    private fun verifySqliteDatabase(dbFile: File) {
        val header = ByteArray(16)
        dbFile.inputStream().use { it.read(header) }
        val magic = String(header, Charsets.US_ASCII)
        if (!magic.startsWith("SQLite format 3")) {
            throw BackupException("Invalid SQLite database file in backup")
        }
        SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { sqlite ->
            sqlite.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                if (!cursor.moveToFirst() || cursor.getString(0) != "ok") {
                    throw BackupException("SQLite integrity check failed")
                }
            }
        }
    }

    private fun writeDirToZip(zos: ZipOutputStream, dir: File, prefix: String): Int {
        if (!dir.exists() || !dir.isDirectory) return 0
        var count = 0
        dir.walkTopDown().filter { it.isFile }.forEach { file ->
            val rel = file.relativeTo(dir).path.replace(File.separatorChar, '/')
            zos.putNextEntry(ZipEntry("$prefix/$rel"))
            file.inputStream().use { it.copyTo(zos) }
            zos.closeEntry()
            count++
        }
        return count
    }

    private fun deriveAesKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, KDF_ITERATIONS, 256)
        return try {
            val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
            SecretKeySpec(encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun readBytesBounded(inputStream: InputStream, maxBytes: Long): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0L
        while (true) {
            val read = inputStream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw BackupException("Backup file exceeds maximum supported size")
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val MAGIC_HEADER = "RLDG01"
        const val CURRENT_FORMAT_VERSION = 1
        const val CURRENT_SCHEMA_VERSION = 1
        private const val KDF_ITERATIONS = 120_000
        private const val MAX_BACKUP_FILE_BYTES = 128L * 1024L * 1024L
        private const val MAX_EXTRACTED_BYTES = 256L * 1024L * 1024L
        private const val MAX_ZIP_ENTRIES = 2_000
    }
}
