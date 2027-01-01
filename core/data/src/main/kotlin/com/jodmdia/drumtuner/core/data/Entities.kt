package com.jodmdia.drumtuner.core.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import androidx.room.TypeConverter
import com.jodmdia.drumtuner.engine.kit.Drift
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.Head
import com.jodmdia.drumtuner.engine.kit.drift
import com.jodmdia.drumtuner.engine.note.spreadCents

@Entity(tableName = "kits")
data class Kit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "drums",
    foreignKeys = [ForeignKey(Kit::class, ["id"], ["kit_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("kit_id")],
)
data class Drum(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "kit_id") val kitId: Long = 0,
    val position: Int = 0,
    val type: DrumType,
    val diameter: Double,
    @ColumnInfo(name = "lug_count") val lugCount: Int,
    @ColumnInfo(name = "batter_head") val batterHead: String = "",
    @ColumnInfo(name = "resonant_head") val resonantHead: String = "",
    /** Planned drum pitch and the matching edge pitches. */
    @ColumnInfo(name = "target_hz") val targetHz: Double? = null,
    @ColumnInfo(name = "batter_lug_hz") val batterLugHz: Double? = null,
    @ColumnInfo(name = "resonant_lug_hz") val resonantLugHz: Double? = null,
    /** The tuning the user liked and saved. */
    @ColumnInfo(name = "saved_hz") val savedHz: Double? = null,
    @ColumnInfo(name = "saved_at") val savedAt: Long? = null,
    /** The latest check against it. */
    @ColumnInfo(name = "checked_hz") val checkedHz: Double? = null,
    @ColumnInfo(name = "checked_at") val checkedAt: Long? = null,
) {
    /** What a check compares with: the saved tuning, or the plan while nothing is saved yet. */
    val referenceHz: Double? get() = savedHz ?: targetHz

    val drift: Drift?
        get() {
            val reference = referenceHz ?: return null
            return checkedHz?.let { drift(reference, it) }
        }

    fun lugTarget(head: Head): Double? = if (head == Head.BATTER) batterLugHz else resonantLugHz
}

data class KitWithDrums(
    @Embedded val kit: Kit,
    @Relation(parentColumn = "id", entityColumn = "kit_id") val unordered: List<Drum>,
) {
    val drums: List<Drum> get() = unordered.sortedBy { it.position }
}

@Entity(
    tableName = "lug_rounds",
    foreignKeys = [ForeignKey(Drum::class, ["id"], ["drum_id"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("drum_id"), Index("taken_at")],
)
data class LugRound(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "drum_id") val drumId: Long? = null,
    val type: DrumType,
    val diameter: Double,
    val head: Head,
    @ColumnInfo(name = "taken_at") val takenAt: Long,
    @ColumnInfo(name = "goal_hz") val goalHz: Double,
    /** Edge pitch per lug, clockwise from the top. */
    val before: List<Double>,
    val after: List<Double>,
) {
    val spreadBefore: Double get() = spreadCents(before)
    val spreadAfter: Double get() = spreadCents(after)
}

internal class Converters {
    @TypeConverter
    fun toText(values: List<Double>): String = values.joinToString(";")

    @TypeConverter
    fun fromText(text: String): List<Double> = if (text.isEmpty()) emptyList() else text.split(';').map(String::toDouble)
}
