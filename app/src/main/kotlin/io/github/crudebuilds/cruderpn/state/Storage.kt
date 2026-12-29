package io.github.crudebuilds.cruderpn.state

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import io.github.crudebuilds.cruderpn.core.Macro
import io.github.crudebuilds.cruderpn.core.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

private const val TAG = "CrudeRPN"

/** Where the state is kept between two uses of the app. */
interface Storage {
    /** What was saved, or the start if there is nothing, or nothing that can be read. */
    suspend fun load(): Saved

    /** Returns at once. The writing follows a moment later. */
    fun save(saved: Saved)
}

/**
 * Keeps the state on the phone, in one file that is replaced as a whole, so that it is never half written.
 * There may be only one of these at a time, so [scope] has to outlive every screen.
 */
class FileStorage(context: Context, private val scope: CoroutineScope) : Storage {
    private val store: DataStore<Saved> = DataStoreFactory.create(
        serializer = SavedSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { Saved() },
        scope = scope,
    ) { context.dataStoreFile(FILE) }

    /** Only the newest state is worth writing, however fast they come. */
    private val waiting = Channel<Saved>(Channel.CONFLATED)

    /** The last one, which may not be written yet when the screen is opened again. */
    @Volatile
    private var newest: Saved? = null

    init {
        scope.launch { for (saved in waiting) write(saved) }
    }

    override suspend fun load(): Saved = newest ?: try {
        store.data.first()
    } catch (e: IOException) {
        Log.e(TAG, "Couldn't load", e)
        Saved()
    }

    override fun save(saved: Saved) {
        newest = saved
        waiting.trySend(saved)
    }

    private suspend fun write(saved: Saved) {
        try {
            store.updateData { saved }
        } catch (e: IOException) {
            // No space, for example. The next step tries again.
            Log.e(TAG, "Couldn't save", e)
        }
    }

    companion object {
        const val FILE = "state.json"
    }
}

/** The state as JSON. The session, the settings and each macro are read apart, so that a mistake in one doesn't cost the others. */
internal object SavedSerializer : Serializer<Saved> {
    private val json = Json {
        // From a newer version, after going back to an older one.
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    override val defaultValue = Saved()

    override suspend fun readFrom(input: InputStream): Saved = decode(input.readBytes().decodeToString())

    override suspend fun writeTo(t: Saved, output: OutputStream) = output.write(json.encodeToString(t).encodeToByteArray())

    fun decode(text: String): Saved {
        val parts = tryTo("read the file") { json.parseToJsonElement(text).jsonObject } ?: throw CorruptionException("Not a saved state")
        return Saved(
            session = parts.read("session", Session.serializer()) ?: defaultValue.session,
            settings = parts.read("settings", Settings.serializer()) ?: defaultValue.settings,
            macros = (parts["macros"] as? JsonArray).orEmpty().mapNotNull { read("a macro", Macro.serializer(), it) },
            used = parts.read("used", Used.serializer()) ?: defaultValue.used,
        )
    }

    private fun <T> JsonObject.read(name: String, type: DeserializationStrategy<T>): T? = this[name]?.let { read("the $name", type, it) }

    private fun <T> read(what: String, type: DeserializationStrategy<T>, from: JsonElement): T? =
        tryTo("read $what") { json.decodeFromJsonElement(type, from) }

    /** What is wrong with a damaged file can be anything, and whatever isn't caught here would end the app at every start. */
    @Suppress("TooGenericExceptionCaught")
    private fun <T> tryTo(what: String, f: () -> T): T? = try {
        f()
    } catch (e: RuntimeException) {
        Log.e(TAG, "Couldn't $what", e)
        null
    } catch (e: StackOverflowError) {
        Log.e(TAG, "Couldn't $what", e)
        null
    }
}
