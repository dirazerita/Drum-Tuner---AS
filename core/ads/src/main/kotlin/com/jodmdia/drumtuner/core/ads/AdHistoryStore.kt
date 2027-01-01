package com.jodmdia.drumtuner.core.ads

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

/** Keeps the history in memory for instant decisions and writes every change to disk. */
internal class AdHistoryStore(context: Context, private val scope: CoroutineScope) {
    private val store = DataStoreFactory.create(
        serializer = HistorySerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { AdHistory() },
        produceFile = { context.dataStoreFile("ad_history.json") },
    )

    /** Strict until the real history is loaded: a fresh history shows no full-screen ad. */
    @Volatile
    var history = AdHistory()
        private set

    private val pending = ArrayList<(AdHistory) -> AdHistory>()
    private var loaded = false

    fun load() {
        scope.launch {
            val stored = store.data.first()
            val merged = synchronized(pending) {
                loaded = true
                pending.fold(stored) { value, change -> change(value) }.also {
                    history = it
                    pending.clear()
                }
            }
            if (merged != stored) store.updateData { merged }
        }
    }

    fun update(change: (AdHistory) -> AdHistory) {
        val next = synchronized(pending) {
            history = change(history)
            if (!loaded) {
                pending += change
                return
            }
            history
        }
        scope.launch { store.updateData { next } }
    }

    private object HistorySerializer : Serializer<AdHistory> {
        private val json = Json { ignoreUnknownKeys = true }
        override val defaultValue = AdHistory()

        override suspend fun readFrom(input: InputStream): AdHistory = try {
            json.decodeFromString(AdHistory.serializer(), input.readBytes().decodeToString())
        } catch (e: SerializationException) {
            throw CorruptionException("Ad history cannot be read", e)
        }

        override suspend fun writeTo(t: AdHistory, output: OutputStream) {
            output.write(json.encodeToString(AdHistory.serializer(), t).encodeToByteArray())
        }
    }
}
