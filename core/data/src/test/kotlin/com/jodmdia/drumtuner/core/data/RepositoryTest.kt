package com.jodmdia.drumtuner.core.data

import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jodmdia.drumtuner.engine.kit.DriftState
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.Head
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, DrumDatabase::class.java).allowMainThreadQueries().build()
    private val file = File.createTempFile("settings", ".json").also { it.delete() }
    private val settings = DataStoreSettingsRepository(DataStoreFactory.create(AppSettingsSerializer) { file })
    private val kits = RoomKitRepository(database.kits(), settings)
    private val rounds = RoomLugRoundRepository(database.rounds())
    private val drums = listOf(
        Drum(type = DrumType.SNARE, diameter = 14.0, lugCount = 10, targetHz = 196.0),
        Drum(type = DrumType.RACK_TOM, diameter = 12.0, lugCount = 6),
    )

    @After
    fun close() = database.close()

    @Test
    fun `a kit keeps its drums in order`() = runTest {
        val id = kits.save("  Live kit ", drums)!!
        val saved = kits.kit(id).first()!!
        assertEquals("Live kit", saved.kit.name)
        assertEquals(listOf(DrumType.SNARE, DrumType.RACK_TOM), saved.drums.map { it.type })
    }

    @Test
    fun `three kits are free and each reward adds five for good`() = runTest {
        repeat(FREE_KIT_SLOTS) { assertNotNull(kits.save("Kit $it", drums)) }
        assertTrue(kits.slots.first().isFull)
        assertNull(kits.save("One more", drums))
        kits.unlockSlots()
        repeat(SLOTS_PER_REWARD) { assertNotNull(kits.save("Extra $it", drums)) }
        assertNull(kits.save("Too many", drums))
        assertEquals(KitSlots(8, 8), kits.slots.first())
    }

    @Test
    fun `a check is compared with the saved tuning, or with the plan before that`() = runTest {
        kits.save("Kit", drums)
        suspend fun snare() = kits.kits.first().single().drums[0]
        assertNull(snare().drift)
        kits.saveCheck(snare().id, 196.5)
        assertEquals(DriftState.STEADY, snare().drift!!.state)
        kits.saveTuning(snare().id, 205.0)
        assertNull("a new tuning starts without a check", snare().drift)
        kits.saveCheck(snare().id, 198.0)
        assertEquals(DriftState.LOWER, snare().drift!!.state)
    }

    @Test
    fun `history outlives the kit`() = runTest {
        val id = kits.save("Kit", drums)!!
        val drum = kits.kit(id).first()!!.drums[1]
        rounds.save(LugRound(drumId = drum.id, type = drum.type, diameter = 12.0, head = Head.BATTER, takenAt = 1, goalHz = 200.0, before = listOf(190.0, 205.5), after = listOf(200.0, 200.1)))
        assertEquals(1, rounds.forDrum(drum.id).first().size)
        kits.delete(id)
        val round = rounds.rounds.first().single()
        assertNull(round.drumId)
        assertEquals(listOf(190.0, 205.5), round.before)
        assertTrue(round.spreadAfter < 1 && round.spreadBefore > 100)
    }

    @Test
    fun `settings survive unknown and missing fields`() = runTest {
        settings.update { it.copy(a4 = 442, readLessons = setOf("seat")) }
        assertEquals(442, settings.settings.first().a4)
        val odd = """{"a4":435,"unknown":true,"theme":"PURPLE"}""".byteInputStream()
        assertEquals(AppSettings(a4 = 435), AppSettingsSerializer.readFrom(odd))
    }
}
