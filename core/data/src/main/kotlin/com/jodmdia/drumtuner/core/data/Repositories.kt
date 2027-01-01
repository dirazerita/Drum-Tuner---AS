package com.jodmdia.drumtuner.core.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** Kits that fit without an ad. */
const val FREE_KIT_SLOTS = 3

/** Extra slots per watched rewarded ad. They stay for good. */
const val SLOTS_PER_REWARD = 5

data class KitSlots(val used: Int, val total: Int) {
    val isFull: Boolean get() = used >= total
}

interface KitRepository {
    val kits: Flow<List<KitWithDrums>>
    val slots: Flow<KitSlots>
    fun kit(id: Long): Flow<KitWithDrums?>
    fun drum(id: Long): Flow<Drum?>

    /** Returns the new id, or null when every slot is taken. */
    suspend fun save(name: String, drums: List<Drum>): Long?
    suspend fun rename(id: Long, name: String)
    suspend fun updateDrum(drum: Drum)
    suspend fun saveTuning(drumId: Long, hz: Double)
    suspend fun saveCheck(drumId: Long, hz: Double)
    suspend fun delete(id: Long)
    suspend fun unlockSlots()
}

interface LugRoundRepository {
    val rounds: Flow<List<LugRound>>
    fun forDrum(drumId: Long): Flow<List<LugRound>>
    suspend fun save(round: LugRound): Long
    suspend fun delete(id: Long)
}

@Singleton
internal class RoomKitRepository @Inject constructor(
    private val dao: KitDao,
    private val settings: SettingsRepository,
) : KitRepository {
    override val kits = dao.kits()
    override val slots = combine(dao.kits(), settings.settings) { kits, s -> KitSlots(kits.size, FREE_KIT_SLOTS + s.extraKitSlots) }
    override fun kit(id: Long) = dao.kit(id)
    override fun drum(id: Long) = dao.drum(id)

    override suspend fun save(name: String, drums: List<Drum>): Long? {
        if (dao.count() >= FREE_KIT_SLOTS + settings.settings.first().extraKitSlots) return null
        return dao.insertWithDrums(Kit(name = name.trim(), createdAt = System.currentTimeMillis()), drums)
    }

    override suspend fun rename(id: Long, name: String) = dao.rename(id, name.trim())
    override suspend fun updateDrum(drum: Drum) = dao.update(drum)
    override suspend fun saveTuning(drumId: Long, hz: Double) = dao.saveTuning(drumId, hz, System.currentTimeMillis())
    override suspend fun saveCheck(drumId: Long, hz: Double) = dao.saveCheck(drumId, hz, System.currentTimeMillis())
    override suspend fun delete(id: Long) = dao.delete(id)
    override suspend fun unlockSlots() = settings.update { it.copy(extraKitSlots = it.extraKitSlots + SLOTS_PER_REWARD) }
}

@Singleton
internal class RoomLugRoundRepository @Inject constructor(private val dao: LugRoundDao) : LugRoundRepository {
    override val rounds = dao.all()
    override fun forDrum(drumId: Long) = dao.forDrum(drumId)
    override suspend fun save(round: LugRound) = dao.insert(round)
    override suspend fun delete(id: Long) = dao.delete(id)
}
