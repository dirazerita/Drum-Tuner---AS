package com.jodmdia.drumtuner.core.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.Head
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeSetting { SYSTEM, DARK, LIGHT }

enum class NoteNameSetting { AUTO, LETTERS, GERMAN, SOLFEGE }

/** How far a hit must rise above the room, in dB. */
enum class Sensitivity(val thresholdDb: Double) { LOW(14.0), NORMAL(9.0), HIGH(7.0) }

enum class LugTolerance(val cents: Double) { FINE(10.0), NORMAL(20.0), RELAXED(35.0) }

@Serializable
data class AppSettings(
    val onboardingDone: Boolean = false,
    val a4: Int = 440,
    val theme: ThemeSetting = ThemeSetting.DARK,
    val noteNames: NoteNameSetting = NoteNameSetting.AUTO,
    val sensitivity: Sensitivity = Sensitivity.NORMAL,
    val lugTolerance: LugTolerance = LugTolerance.NORMAL,
    val voicePrompts: Boolean = false,
    val keepScreenOn: Boolean = true,
    val usageStatistics: Boolean = true,
    val extraKitSlots: Int = 0,
    val drumType: DrumType = DrumType.RACK_TOM,
    val drumDiameter: Int = 12,
    /** A drum from a saved kit that the Tuner and Lugs screens work on, if any. */
    val activeDrumId: Long? = null,
    val lugCount: Int = 6,
    val head: Head = Head.BATTER,
    /** Manual search range for centre hits. Null means it follows the drum. */
    val rangeLowHz: Double? = null,
    val rangeHighHz: Double? = null,
    val bpm: Int = 100,
    val beatsPerBar: Int = 4,
    val subdivision: Int = 1,
    val accentFirst: Boolean = true,
    val readLessons: Set<String> = emptySet(),
    val coreActions: Int = 0,
    val lastReviewPromptAt: Long = 0,
)

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun update(change: (AppSettings) -> AppSettings)
}

@Singleton
internal class DataStoreSettingsRepository @Inject constructor(
    private val store: DataStore<AppSettings>,
) : SettingsRepository {
    override val settings: Flow<AppSettings> = store.data

    override suspend fun update(change: (AppSettings) -> AppSettings) {
        store.updateData(change)
    }
}

internal object AppSettingsSerializer : Serializer<AppSettings> {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }
    override val defaultValue = AppSettings()

    override suspend fun readFrom(input: InputStream): AppSettings = try {
        json.decodeFromString(AppSettings.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Settings cannot be read", e)
    }

    override suspend fun writeTo(t: AppSettings, output: OutputStream) {
        output.write(json.encodeToString(AppSettings.serializer(), t).encodeToByteArray())
    }
}
