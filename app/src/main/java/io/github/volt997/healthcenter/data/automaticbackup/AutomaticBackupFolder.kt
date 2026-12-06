package io.github.volt997.healthcenter.data.automaticbackup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import io.github.volt997.healthcenter.domain.BackupContainer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class AutomaticBackupFile(
    val uri: Uri,
    val name: String,
    val lastModified: Long,
)

/** Testable boundary around the user-selected SAF folder. */
interface AutomaticBackupFolder {
    val displayName: String?

    fun write(name: String, bytes: ByteArray): Uri

    fun read(uri: Uri): ByteArray

    fun listAutomaticBackups(): List<AutomaticBackupFile>

    fun delete(file: AutomaticBackupFile)
}

class SafBackupFolder(
    context: Context,
    treeUri: Uri,
) : AutomaticBackupFolder {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val tree = DocumentFile.fromTreeUri(appContext, treeUri)
        ?: throw IllegalArgumentException("The backup folder is unavailable")

    override val displayName: String?
        get() = tree.name

    override fun write(name: String, bytes: ByteArray): Uri {
        require(tree.exists() && tree.isDirectory && tree.canWrite()) {
            "The backup folder is not writable"
        }
        // Orphaned partials from a killed worker are never useful. Never touch the final
        // document here: it must survive until the new file has been written and validated.
        tree.listFiles()
            .filter { it.name?.startsWith(AutomaticBackupFiles.PREFIX) == true }
            .filter { it.name?.endsWith(".hcb.part") == true }
            .forEach { runCatching { it.delete() } }
        val temporary = tree.createFile(BackupContainer.MIME_TYPE, "$name.part")
            ?: throw IllegalStateException("Could not create the temporary backup file")
        try {
            resolver.openOutputStream(temporary.uri, "w")?.use { output ->
                output.write(bytes)
                output.flush()
            } ?: throw IllegalStateException("Could not open the backup file for writing")
            val renamed = runCatching {
                android.provider.DocumentsContract.renameDocument(
                    resolver,
                    temporary.uri,
                    name,
                )
            }.getOrNull()
            if (renamed != null) return renamed

            // SAF does not guarantee rename support. Copy the completed temp document into a
            // uniquely named final document instead of failing the whole backup.
            val final = tree.createFile(BackupContainer.MIME_TYPE, name)
                ?: throw IllegalStateException("Could not create the backup file")
            try {
                resolver.openInputStream(temporary.uri)?.use { input ->
                    resolver.openOutputStream(final.uri, "w")?.use(input::copyTo)
                        ?: throw IllegalStateException("Could not open the final backup for writing")
                } ?: throw IllegalStateException("Could not read the temporary backup")
                runCatching { temporary.delete() }
                return final.uri
            } catch (error: Exception) {
                runCatching { final.delete() }
                throw error
            }
        } catch (error: Exception) {
            runCatching { temporary.delete() }
            throw error
        }
    }

    override fun read(uri: Uri): ByteArray =
        resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Could not read the written backup")

    override fun listAutomaticBackups(): List<AutomaticBackupFile> = tree.listFiles()
        .mapNotNull { file ->
            val name = file.name ?: return@mapNotNull null
            if (!AutomaticBackupFiles.isAutomatic(name)) return@mapNotNull null
            AutomaticBackupFile(uri = file.uri, name = name, lastModified = file.lastModified())
        }
        .sortedByDescending { it.name }

    override fun delete(file: AutomaticBackupFile) {
        DocumentFile.fromSingleUri(appContext, file.uri)?.delete()
    }
}

object AutomaticBackupFiles {
    const val PREFIX = "health-center-auto-"
    const val KEEP = 7
    private const val SUFFIX = ".hcb"
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss-SSS")

    fun name(now: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        "$PREFIX${formatter.format(now.atZone(zone))}$SUFFIX"

    fun isAutomatic(name: String): Boolean =
        name.startsWith(PREFIX) && name.endsWith(SUFFIX) && !name.endsWith("$SUFFIX.part")

    /** Files to remove after a successful write: only old automatic files beyond [KEEP]. */
    fun expired(files: List<AutomaticBackupFile>): List<AutomaticBackupFile> =
        files.filter { isAutomatic(it.name) }
            .sortedByDescending { it.name }
            .drop(KEEP)
}
