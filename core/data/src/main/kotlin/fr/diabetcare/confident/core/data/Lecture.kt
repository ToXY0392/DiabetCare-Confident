package fr.diabetcare.confident.core.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import fr.diabetcare.confident.core.model.GlucoseFreshness
import fr.diabetcare.confident.core.model.GlucoseReading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Lecture CGM. Unicité (capteur, horodatage) : un backfill répété n'est pas stocké deux fois. */
@Entity(
    tableName = "lecture",
    indices = [Index(value = ["capteur", "horodatageEpochMs"], unique = true)],
)
data class LectureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val capteur: String,
    val valeurMgDl: Int,
    val tendance: String,
    val deltaMgDl: Int,
    val horodatageEpochMs: Long,
)

@Dao
interface LectureDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserer(entity: LectureEntity): Long

    @Query("SELECT * FROM lecture ORDER BY horodatageEpochMs DESC LIMIT 1")
    fun derniere(): Flow<LectureEntity?>

    @Query("SELECT COUNT(*) FROM lecture")
    suspend fun nombre(): Int
}

class LectureRepository(
    private val dao: LectureDao,
    private val nowEpochMs: () -> Long = System::currentTimeMillis,
) {
    /** Fraîcheur évaluée à l'émission (au changement de lecture). */
    val derniere: Flow<GlucoseReading?> = dao.derniere().map { e ->
        e?.let {
            GlucoseReading(
                valueMgDl = it.valeurMgDl,
                trend = it.tendance,
                deltaMgDl = it.deltaMgDl,
                timestampEpochMs = it.horodatageEpochMs,
                stale = GlucoseFreshness.isStale(it.horodatageEpochMs, nowEpochMs()),
            )
        }
    }

    /** True si la lecture est nouvelle, false si déjà stockée. */
    suspend fun enregistrer(capteur: String, reading: GlucoseReading): Boolean =
        dao.inserer(
            LectureEntity(
                capteur = capteur,
                valeurMgDl = reading.valueMgDl,
                tendance = reading.trend,
                deltaMgDl = reading.deltaMgDl,
                horodatageEpochMs = reading.timestampEpochMs,
            ),
        ) != -1L
}
