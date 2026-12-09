package moe.shizuku.manager.shell

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.util.Base64OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FilterOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal object TerminalExport {
    private const val COMMAND = "nroot"
    private const val DEX = "nroot.dex"
    private const val SETUP = "nroot-setup.sh"
    private const val BUNDLE = "nroot-files.zip"

    /** One tap creates one file in Downloads. No broad storage permission needed. */
    suspend fun export(context: Context, setup: Boolean): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val requestedName = if (setup) SETUP else BUNDLE
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, requestedName)
            put(MediaStore.Downloads.MIME_TYPE, if (setup) "application/x-sh" else "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = checkNotNull(resolver.insert(collection, values)) { "Downloads is unavailable" }
        try {
            checkNotNull(resolver.openOutputStream(uri, "w")).buffered().use { out ->
                if (setup) writeSetup(context, out) else writeZip(context, out)
            }
            // MediaStore may suffix the filename when a previous export still exists.
            val name = resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: requestedName
            val published = resolver.update(uri, ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }, null, null)
            check(published == 1) { "Could not publish the download" }
            name
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }

    private fun writeSetup(context: Context, out: OutputStream) {
        context.assets.open("nroot-setup.template").use { it.copyTo(out) }
        fun append(label: String, asset: String) {
            out.write("\n$label\n".toByteArray())
            Base64OutputStream(out, Base64.NO_CLOSE).use { encoded ->
                context.assets.open(asset).use { it.copyTo(encoded) }
            }
        }
        append("__NROOT_COMMAND__", COMMAND)
        append("__NROOT_DEX__", DEX)
        out.write("\n__NROOT_END__\n".toByteArray())
    }

    private fun writeZip(context: Context, out: OutputStream) {
        ZipOutputStream(object : FilterOutputStream(out) {
            override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
            override fun close() = flush()
        }).use { zip ->
            for (name in listOf(COMMAND, DEX)) {
                zip.putNextEntry(ZipEntry(name))
                context.assets.open(name).use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun setupCommand(name: String, withAdb: Boolean = false): String {
        val safeName = name.replace("'", "'\"'\"'")
        return "termux-setup-storage && bash \"\$HOME/storage/downloads/\"'$safeName'" + if (withAdb) " --adb" else ""
    }
}
