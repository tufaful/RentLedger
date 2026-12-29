package com.example.core.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import android.util.Base64InputStream
import android.util.Base64OutputStream
import com.example.core.database.RentLedgerDatabase
import com.example.domain.model.BackupHistoryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.DigestInputStream
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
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
        val token = UUID.randomUUID().toString()
        val plainZipFile = File(context.cacheDir, "backup_plain_$token.zip")
        val cipherFile = File(context.cacheDir, "backup_cipher_$token.bin")

        try {
            // 1. Stream DB, attachments, receipts, and manifest into a temp ZIP file
            BufferedOutputStream(plainZipFile.outputStream()).use { bos ->
                ZipOutputStream(bos).use { zos ->
                    zos.putNextEntry(ZipEntry("rentledger.db"))
                    dbFile.inputStream().use { it.copyTo(zos, BUFFER_SIZE) }
                    zos.closeEntry()

                    var attCount = 0
                    attCount += writeDirToZip(zos, attachmentRoot, "attachments")
                    attCount += writeDirToZip(zos, receiptsRoot, "receipts")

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
            }

            // 2. Single streaming pass to compute SHA-256 and AES-GCM encrypt to temp cipher file
            val salt = ByteArray(16).also { random.nextBytes(it) }
            val iv = ByteArray(12).also { random.nextBytes(it) }
            val key = deriveAesKey(password, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            }
            val digest = MessageDigest.getInstance("SHA-256")
            DigestInputStream(BufferedInputStream(plainZipFile.inputStream()), digest).use { dis ->
                CipherOutputStream(BufferedOutputStream(cipherFile.outputStream()), cipher).use { cos ->
                    dis.copyTo(cos, BUFFER_SIZE)
                }
            }
            val checksum = digest.digest().toHexString()

            // 3. Stream RLDG01 JSON envelope while Base64-encoding the ciphertext file
            val countingOut = CountingOutputStream(BufferedOutputStream(outputStream))
            val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val prefix = buildString {
                append(MAGIC_HEADER)
                append("{\"formatVersion\":")
                append(CURRENT_FORMAT_VERSION)
                append(",\"schemaVersion\":")
                append(CURRENT_SCHEMA_VERSION)
                append(",\"createdAt\":")
                append(now)
                append(",\"saltBase64\":\"")
                append(saltB64)
                append("\",\"ivBase64\":\"")
                append(ivB64)
                append("\",\"payloadSha256\":\"")
                append(checksum)
                append("\",\"cipherTextBase64\":\"")
            }
            countingOut.write(prefix.toByteArray(Charsets.UTF_8))
            Base64OutputStream(NonClosingOutputStream(countingOut), Base64.NO_WRAP).use { b64Out ->
                BufferedInputStream(cipherFile.inputStream()).use { cis ->
                    cis.copyTo(b64Out, BUFFER_SIZE)
                }
            }
            countingOut.write("\"}".toByteArray(Charsets.UTF_8))
            countingOut.flush()

            BackupHistoryItem(
                id = UUID.randomUUID().toString(),
                fileName = fileName,
                formatVersion = CURRENT_FORMAT_VERSION,
                schemaVersion = CURRENT_SCHEMA_VERSION,
                checksumSha256 = checksum,
                sizeBytes = countingOut.count,
                operationType = "EXPORT",
                status = "VERIFIED",
                createdAt = now
            )
        } finally {
            plainZipFile.delete()
            cipherFile.delete()
        }
    }

    suspend fun restoreEncryptedBackup(
        inputStream: InputStream,
        password: String,
        fileName: String
    ): BackupHistoryItem = withContext(Dispatchers.IO) {
        if (password.isBlank()) throw BackupException("Password is required to decrypt backup")

        val token = UUID.randomUUID().toString()
        val envelopeFile = File(context.cacheDir, "restore_env_$token.rledger")
        val cipherB64File = File(context.cacheDir, "restore_b64_$token.txt")
        val plainZipFile = File(context.cacheDir, "restore_plain_$token.zip")
        val stagingDir = File(context.cacheDir, "restore_stage_$token").apply { mkdirs() }
        val preRestoreDir = File(context.filesDir, "pre_restore").apply { mkdirs() }
        val preRestoreFile = File(preRestoreDir, "pre_restore_${System.currentTimeMillis()}.db")

        try {
            // 1. Copy incoming stream to a bounded temp file
            val totalBytes = copyBounded(inputStream, envelopeFile, MAX_BACKUP_FILE_BYTES)
            val magicBytes = MAGIC_HEADER.toByteArray(Charsets.US_ASCII)
            if (totalBytes <= magicBytes.size) {
                throw BackupException("Invalid .rledger backup file header")
            }
            val fileHeader = ByteArray(magicBytes.size)
            envelopeFile.inputStream().use { ins ->
                if (ins.read(fileHeader) != magicBytes.size || !fileHeader.contentEquals(magicBytes)) {
                    throw BackupException("Invalid .rledger backup file header")
                }
            }

            // 2. Stream-parse metadata fields and write cipherTextBase64 directly to temp file
            val metadata = parseEnvelopeStreaming(envelopeFile, magicBytes.size, cipherB64File)
            val formatVersion = metadata.formatVersion
                ?: throw BackupException("Corrupted backup metadata")
            val schemaVersion = metadata.schemaVersion
                ?: throw BackupException("Corrupted backup metadata")
            val saltBase64 = metadata.saltBase64
                ?: throw BackupException("Corrupted backup metadata")
            val ivBase64 = metadata.ivBase64
                ?: throw BackupException("Corrupted backup metadata")
            val expectedChecksum = metadata.payloadSha256
                ?: throw BackupException("Corrupted backup metadata")
            if (!metadata.hasCipherText) {
                throw BackupException("Corrupted backup metadata")
            }

            if (formatVersion > CURRENT_FORMAT_VERSION) {
                throw BackupException("Unsupported backup format version $formatVersion")
            }
            if (schemaVersion > CURRENT_SCHEMA_VERSION) {
                throw BackupException("Backup was created by a newer database schema ($schemaVersion)")
            }

            val salt = try {
                Base64.decode(saltBase64, Base64.NO_WRAP)
            } catch (e: Exception) {
                throw BackupException("Corrupted backup metadata", e)
            }
            val iv = try {
                Base64.decode(ivBase64, Base64.NO_WRAP)
            } catch (e: Exception) {
                throw BackupException("Corrupted backup metadata", e)
            }
            val key = deriveAesKey(password, salt)

            // 3. Stream Base64 decode -> AES-GCM decrypt -> SHA-256 verify into temp plain ZIP file
            val actualChecksum = try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                    init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                }
                val digest = MessageDigest.getInstance("SHA-256")
                BufferedInputStream(cipherB64File.inputStream()).use { rawIn ->
                    Base64InputStream(rawIn, Base64.NO_WRAP).use { b64In ->
                        CipherInputStream(b64In, cipher).use { cis ->
                            BufferedOutputStream(plainZipFile.outputStream()).use { out ->
                                val buffer = ByteArray(BUFFER_SIZE)
                                var totalDecrypted = 0L
                                while (true) {
                                    val read = cis.read(buffer)
                                    if (read <= 0) break
                                    totalDecrypted += read
                                    if (totalDecrypted > MAX_EXTRACTED_BYTES) {
                                        throw BackupException("Backup archive exceeds safe extraction size limit")
                                    }
                                    digest.update(buffer, 0, read)
                                    out.write(buffer, 0, read)
                                }
                            }
                        }
                    }
                }
                digest.digest().toHexString()
            } catch (e: BackupException) {
                throw e
            } catch (e: AEADBadTagException) {
                throw BackupException("Incorrect backup password or tampered file", e)
            } catch (e: IOException) {
                val cause = e.cause
                if (cause is AEADBadTagException || cause is GeneralSecurityException) {
                    throw BackupException("Incorrect backup password or tampered file", e)
                }
                throw BackupException("Incorrect backup password or tampered file", e)
            } catch (e: Exception) {
                throw BackupException("Failed to decrypt backup", e)
            }

            if (plainZipFile.length() == 0L) {
                throw BackupException("Incorrect backup password or tampered file")
            }
            if (!actualChecksum.equals(expectedChecksum, ignoreCase = true)) {
                throw BackupException("Backup checksum verification failed")
            }

            // 4. Extract ZIP into staging dir before touching live DB
            var stagedDb: File? = null
            var manifestFound = false
            var entryCount = 0
            var totalExtractedBytes = 0L
            ZipInputStream(BufferedInputStream(plainZipFile.inputStream())).use { zis ->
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
                        BufferedOutputStream(outFile.outputStream()).use { out ->
                            val buffer = ByteArray(BUFFER_SIZE)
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

            // 5. Create pre-restore safety snapshot of current live DB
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

                // Always replace attachments/receipts directories so stale files never survive restore
                val targetAttachments = File(context.filesDir, "attachments")
                targetAttachments.deleteRecursively()
                val stagedAttachments = File(stagingDir, "attachments")
                if (stagedAttachments.exists()) {
                    stagedAttachments.copyRecursively(targetAttachments, overwrite = true)
                }

                val targetReceipts = File(context.filesDir, "receipts")
                targetReceipts.deleteRecursively()
                val stagedReceipts = File(stagingDir, "receipts")
                if (stagedReceipts.exists()) {
                    stagedReceipts.copyRecursively(targetReceipts, overwrite = true)
                }

                databaseReopener()
            } catch (swapError: Exception) {
                if (preRestoreFile.exists()) {
                    preRestoreFile.copyTo(liveDbFile, overwrite = true)
                }
                databaseReopener()
                throw BackupException("Restore failed and rolled back safely: ${swapError.message}", swapError)
            }

            // 6. Prune pre-restore snapshots to retain only the most recent safety copy
            prunePreRestoreSnapshots(preRestoreDir, keepCount = 1)

            BackupHistoryItem(
                id = UUID.randomUUID().toString(),
                fileName = fileName,
                formatVersion = formatVersion,
                schemaVersion = schemaVersion,
                checksumSha256 = actualChecksum,
                sizeBytes = totalBytes,
                operationType = "RESTORE",
                status = "VERIFIED",
                createdAt = System.currentTimeMillis()
            )
        } finally {
            envelopeFile.delete()
            cipherB64File.delete()
            plainZipFile.delete()
            stagingDir.deleteRecursively()
        }
    }

    private data class EnvelopeMetadata(
        var formatVersion: Int? = null,
        var schemaVersion: Int? = null,
        var createdAt: Long? = null,
        var saltBase64: String? = null,
        var ivBase64: String? = null,
        var payloadSha256: String? = null,
        var hasCipherText: Boolean = false
    )

    private fun parseEnvelopeStreaming(
        envelopeFile: File,
        headerOffset: Int,
        cipherB64Out: File
    ): EnvelopeMetadata {
        val meta = EnvelopeMetadata()
        BufferedInputStream(envelopeFile.inputStream()).use { rawIn ->
            var skipped = 0L
            while (skipped < headerOffset) {
                val n = rawIn.skip(headerOffset - skipped)
                if (n <= 0) {
                    if (rawIn.read() == -1) throw BackupException("Corrupted backup metadata")
                    skipped++
                } else {
                    skipped += n
                }
            }

            fun readNextNonWs(): Int {
                while (true) {
                    val b = rawIn.read()
                    if (b == -1) return -1
                    if (b != ' '.code && b != '\n'.code && b != '\r'.code && b != '\t'.code) {
                        return b
                    }
                }
            }

            fun readJsonString(maxLen: Int): String {
                val sb = StringBuilder()
                while (true) {
                    val b = rawIn.read()
                    if (b == -1) throw BackupException("Corrupted backup metadata")
                    if (b == '"'.code) return sb.toString()
                    if (b == '\\'.code) {
                        val esc = rawIn.read()
                        if (esc == -1) throw BackupException("Corrupted backup metadata")
                        when (esc) {
                            '"'.code, '\\'.code, '/'.code -> sb.append(esc.toChar())
                            'b'.code -> sb.append('\b')
                            'f'.code -> sb.append('\u000C')
                            'n'.code -> sb.append('\n')
                            'r'.code -> sb.append('\r')
                            't'.code -> sb.append('\t')
                            'u'.code -> {
                                val hex = ByteArray(4)
                                if (rawIn.read(hex) != 4) throw BackupException("Corrupted backup metadata")
                                val code = String(hex, Charsets.US_ASCII).toIntOrNull(16)
                                    ?: throw BackupException("Corrupted backup metadata")
                                sb.append(code.toChar())
                            }
                            else -> throw BackupException("Corrupted backup metadata")
                        }
                    } else {
                        sb.append(b.toChar())
                    }
                    if (sb.length > maxLen) throw BackupException("Backup metadata field exceeds limit")
                }
            }

            fun streamCipherBase64ToFile(target: File) {
                BufferedOutputStream(target.outputStream()).use { out ->
                    val buf = ByteArray(BUFFER_SIZE)
                    var pos = 0
                    while (true) {
                        val b = rawIn.read()
                        if (b == -1) throw BackupException("Corrupted backup metadata")
                        if (b == '"'.code) break
                        if (b == '\\'.code) {
                            val esc = rawIn.read()
                            if (esc == -1) throw BackupException("Corrupted backup metadata")
                            val decoded = if (esc == '/'.code) '/'.code else esc
                            buf[pos++] = decoded.toByte()
                        } else if (b != ' '.code && b != '\n'.code && b != '\r'.code && b != '\t'.code) {
                            buf[pos++] = b.toByte()
                        }
                        if (pos == buf.size) {
                            out.write(buf, 0, pos)
                            pos = 0
                        }
                    }
                    if (pos > 0) {
                        out.write(buf, 0, pos)
                    }
                }
            }

            fun readNumberToken(firstByte: Int): String {
                val sb = StringBuilder().append(firstByte.toChar())
                while (true) {
                    rawIn.mark(1)
                    val b = rawIn.read()
                    if (b == -1 || b == ','.code || b == '}'.code ||
                        b == ' '.code || b == '\n'.code || b == '\r'.code || b == '\t'.code
                    ) {
                        if (b != -1) rawIn.reset()
                        break
                    }
                    sb.append(b.toChar())
                    if (sb.length > 64) throw BackupException("Corrupted backup metadata")
                }
                return sb.toString()
            }

            fun skipUnknownValue(firstByte: Int) {
                when (firstByte) {
                    '"'.code -> readJsonString(64 * 1024)
                    '{'.code, '['.code -> {
                        var depth = 1
                        var inStr = false
                        var escaped = false
                        while (depth > 0) {
                            val b = rawIn.read()
                            if (b == -1) throw BackupException("Corrupted backup metadata")
                            if (inStr) {
                                if (escaped) escaped = false
                                else if (b == '\\'.code) escaped = true
                                else if (b == '"'.code) inStr = false
                            } else {
                                when (b) {
                                    '"'.code -> inStr = true
                                    '{'.code, '['.code -> depth++
                                    '}'.code, ']'.code -> depth--
                                }
                            }
                        }
                    }
                    else -> readNumberToken(firstByte)
                }
            }

            if (readNextNonWs() != '{'.code) {
                throw BackupException("Corrupted backup metadata")
            }
            var ch = readNextNonWs()
            while (ch != '}'.code) {
                if (ch != '"'.code) throw BackupException("Corrupted backup metadata")
                val key = readJsonString(128)
                if (readNextNonWs() != ':'.code) throw BackupException("Corrupted backup metadata")
                val valStart = readNextNonWs()
                when (key) {
                    "formatVersion" -> meta.formatVersion = readNumberToken(valStart).toIntOrNull()
                    "schemaVersion" -> meta.schemaVersion = readNumberToken(valStart).toIntOrNull()
                    "createdAt" -> meta.createdAt = readNumberToken(valStart).toLongOrNull()
                    "saltBase64" -> {
                        if (valStart != '"'.code) throw BackupException("Corrupted backup metadata")
                        meta.saltBase64 = readJsonString(4096)
                    }
                    "ivBase64" -> {
                        if (valStart != '"'.code) throw BackupException("Corrupted backup metadata")
                        meta.ivBase64 = readJsonString(4096)
                    }
                    "payloadSha256" -> {
                        if (valStart != '"'.code) throw BackupException("Corrupted backup metadata")
                        meta.payloadSha256 = readJsonString(256)
                    }
                    "cipherTextBase64" -> {
                        if (valStart != '"'.code) throw BackupException("Corrupted backup metadata")
                        streamCipherBase64ToFile(cipherB64Out)
                        meta.hasCipherText = true
                    }
                    else -> skipUnknownValue(valStart)
                }
                ch = readNextNonWs()
                if (ch == ','.code) {
                    ch = readNextNonWs()
                } else if (ch != '}'.code) {
                    throw BackupException("Corrupted backup metadata")
                }
            }
        }
        return meta
    }

    private fun prunePreRestoreSnapshots(preRestoreDir: File, keepCount: Int) {
        val snapshots = preRestoreDir.listFiles { file ->
            file.isFile && file.name.startsWith("pre_restore_") && file.name.endsWith(".db")
        } ?: return
        snapshots.sortedByDescending { it.lastModified() }
            .drop(keepCount)
            .forEach { it.delete() }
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
            file.inputStream().use { it.copyTo(zos, BUFFER_SIZE) }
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

    private fun copyBounded(inputStream: InputStream, targetFile: File, maxBytes: Long): Long {
        var total = 0L
        BufferedOutputStream(targetFile.outputStream()).use { out ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = inputStream.read(buffer)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    throw BackupException("Backup file exceeds maximum supported size")
                }
                out.write(buffer, 0, read)
            }
        }
        return total
    }

    private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }

    private class CountingOutputStream(delegate: OutputStream) : FilterOutputStream(delegate) {
        var count: Long = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            count += len
        }
    }

    private class NonClosingOutputStream(delegate: OutputStream) : FilterOutputStream(delegate) {
        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
        }

        override fun close() {
            flush()
        }
    }

    companion object {
        const val MAGIC_HEADER = "RLDG01"
        const val CURRENT_FORMAT_VERSION = 1
        const val CURRENT_SCHEMA_VERSION = 1
        private const val BUFFER_SIZE = 8 * 1024
        private const val KDF_ITERATIONS = 120_000
        private const val MAX_BACKUP_FILE_BYTES = 128L * 1024L * 1024L
        private const val MAX_EXTRACTED_BYTES = 256L * 1024L * 1024L
        private const val MAX_ZIP_ENTRIES = 2_000
    }
}
