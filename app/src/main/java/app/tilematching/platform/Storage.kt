package app.tilematching.platform

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import app.tilematching.domain.SheetCache
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * The files in this app's private storage: the game in progress, the sheet link with the last good
 * copy of the settings, and her best Memory scores. Writes are atomic, so a power cut leaves the previous file.
 * Blocking; call off the main thread.
 */
class Storage(context: Context) {

    private val gameFile = AtomicFile(File(context.filesDir, "game.json"))
    private val sheetFile = AtomicFile(File(context.filesDir, "sheet.json"))
    private val bestFile = AtomicFile(File(context.filesDir, "best.json"))
    private val bestSerializer = MapSerializer(Int.serializer(), Int.serializer())
    private val json = Json { ignoreUnknownKeys = true }

    fun readGame(): String? = read(gameFile)

    fun writeGame(text: String) = write(gameFile, text)

    fun readSheet(): SheetCache = try {
        read(sheetFile)?.let { json.decodeFromString(SheetCache.serializer(), it) } ?: SheetCache()
    } catch (_: Exception) {
        SheetCache()
    }

    fun writeSheet(cache: SheetCache) = write(sheetFile, json.encodeToString(SheetCache.serializer(), cache))

    /** Her fewest turns in a finished Memory game, by number of pairs. */
    fun readBest(): Map<Int, Int> = try {
        read(bestFile)?.let { json.decodeFromString(bestSerializer, it) } ?: emptyMap()
    } catch (_: Exception) {
        emptyMap()
    }

    fun writeBest(best: Map<Int, Int>) = write(bestFile, json.encodeToString(bestSerializer, best))

    private fun read(file: AtomicFile): String? = try {
        file.readFully().decodeToString()
    } catch (_: IOException) {
        null
    }

    private fun write(file: AtomicFile, text: String) {
        var out: FileOutputStream? = null
        try {
            out = file.startWrite()
            out.write(text.encodeToByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            Log.e("Storage", "Saving ${file.baseFile.name} failed", e)
            file.failWrite(out)
        }
    }
}
