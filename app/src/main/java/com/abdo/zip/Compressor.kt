package com.abdo.zip

import android.content.Context
import android.net.Uri
import org.apache.commons.compress.archivers.sevenz.*
import org.tukaani.xz.LZMA2Options
import java.io.File

object Compressor {
    fun fmt(b: Long): String = when {
        b >= 1L shl 30 -> "%.2f GB".format(b / 1073741824.0)
        b >= 1L shl 20 -> "%.1f MB".format(b / 1048576.0)
        b >= 1L shl 10 -> "%.1f KB".format(b / 1024.0)
        else -> "$b B"
    }

    fun compress(ctx: Context, inputs: List<Triple<Uri, String, Long>>, dest: File, preset: Int, progress: (Long) -> Unit) {
        try { run(ctx, inputs, dest, preset, progress) }
        catch (e: OutOfMemoryError) { dest.delete(); run(ctx, inputs, dest, minOf(preset, 6), progress) }
    }

    private fun run(ctx: Context, inputs: List<Triple<Uri, String, Long>>, dest: File, preset: Int, progress: (Long) -> Unit) {
        dest.delete()
        val used = HashSet<String>()
        SevenZOutputFile(dest).use { out ->
            out.setContentMethods(listOf(SevenZMethodConfiguration(SevenZMethod.LZMA2, LZMA2Options(preset))))
            var done = 0L
            var lastReport = 0L
            val buf = ByteArray(1 shl 16)
            for ((uri, name0, _) in inputs) {
                var name = name0; var n = 1
                while (!used.add(name)) { name = "($n) $name0"; n++ }
                val e = SevenZArchiveEntry().apply { this.name = name }
                out.putArchiveEntry(e)
                ctx.contentResolver.openInputStream(uri)!!.use { ins ->
                    while (true) {
                        val r = ins.read(buf); if (r < 0) break
                        out.write(buf, 0, r); done += r
                        if (done - lastReport > (1 shl 20)) { lastReport = done; progress(done) }
                    }
                }
                out.closeArchiveEntry()
            }
            progress(done)
        }
    }

    // Reads every byte back; 7z CRC mismatch throws IOException.
    fun verify(f: File, progress: (Long) -> Unit) {
        SevenZFile.builder().setFile(f).get().use { z ->
            val buf = ByteArray(1 shl 16)
            var done = 0L; var last = 0L
            while (true) {
                z.nextEntry ?: break
                while (true) {
                    val r = z.read(buf); if (r < 0) break
                    done += r
                    if (done - last > (1 shl 20)) { last = done; progress(done) }
                }
            }
        }
    }
}
