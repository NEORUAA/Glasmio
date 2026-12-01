package io.github.neoruaa.glasmio.icons

import android.content.Context
import android.content.res.AssetManager
import com.nevoit.sfcompose.symbols.SymbolAssetStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

/** Shares SFCompose's decoded symbol cache across all Glasmio controls in the application. */
internal class GlasmioSfComposeAssets private constructor(private val assets: AssetManager) {
    private data class Slice(val shard: Int, val offset: Int, val length: Int)

    private val slices by lazy {
        assets.open("$DIRECTORY/index.sfc").use { stream ->
            GZIPInputStream(stream).bufferedReader().use { reader ->
                check(reader.readLine() == "GSFC1") { "Unsupported Glasmio SFCompose asset index" }
                buildMap {
                    reader.forEachLine { line ->
                        val (path, shard, offset, length) = line.split('\t', limit = 4)
                        put(path, Slice(shard.toInt(), offset.toInt(), length.toInt()))
                    }
                }
            }
        }
    }

    val store: SymbolAssetStore = SymbolAssetStore.fromDataSource(::openPayload)

    // Stored assets can seek directly. A compressed shard bounds the fallback seek to 1 MiB.
    private fun openPayload(path: String): InputStream {
        val slice = slices.getValue(path)
        val bytes = ByteArray(slice.length)
        DataInputStream(assets.open("$DIRECTORY/${slice.shard}.sfc", AssetManager.ACCESS_RANDOM)).use { input ->
            check(input.skipBytes(slice.offset) == slice.offset) { "Truncated SFCompose shard for $path" }
            input.readFully(bytes)
        }
        return ByteArrayInputStream(bytes)
    }

    private val names = lazy {
        assets.open("$DIRECTORY/names.sfc").use { stream ->
            GZIPInputStream(stream).bufferedReader().useLines { lines ->
                buildMap {
                    for (line in lines) {
                        val separator = line.indexOf('\t')
                        if (separator < 0) put(line, line)
                        else put(line.substring(0, separator), line.substring(separator + 1))
                    }
                }
            }
        }
    }

    suspend fun resolveName(name: String): String? =
        if (names.isInitialized()) names.value[name]
        else withContext(Dispatchers.IO) { names.value[name] }

    companion object {
        private const val DIRECTORY = "glasmio/sfcompose"
        private var instance: GlasmioSfComposeAssets? = null

        @Synchronized
        fun get(context: Context): GlasmioSfComposeAssets =
            instance ?: GlasmioSfComposeAssets(context.applicationContext.assets).also { instance = it }
    }
}
