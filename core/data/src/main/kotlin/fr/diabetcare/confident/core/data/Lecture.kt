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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow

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

    @Query("DELETE FROM lecture WHERE horodatageEpochMs < :limiteEpochMs")
    suspend fun effacerAvant(limiteEpochMs: Long)

    @Query("SELECT COUNT(*) FROM lecture")
    suspend fun nombre(): Int
}

class LectureRepository(
    private val dao: LectureDao,
    private val nowEpochMs: () -> Long = System::currentTimeMillis,
    private val intervalleFraicheurMs: Long = 5 * 60_000L, // rythme du G7
) {
    /**
     * Fraîcheur réévaluée à chaque nouvelle lecture ET chaque minute : une lecture affichée
     * passe « ancienne » d'elle-même, sans attendre la suivante.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val derniere: Flow<GlucoseReading?> = dao.derniere().flatMapLatest { e ->
        flow {
            while (true) {
                emit(e?.versModele())
                if (e == null) break
                delay(intervalleFraicheurMs)
            }
        }
    }.distinctUntilChanged()

    private fun LectureEntity.versModele() = GlucoseReading(
        valueMgDl = valeurMgDl,
        trend = tendance,
        deltaMgDl = deltaMgDl,
        timestampEpochMs = horodatageEpochMs,
        stale = GlucoseFreshness.isStale(horodatageEpochMs, nowEpochMs()),
    )

    /** True si la lecture est nouvelle, false si déjà stockée. */
    suspend fun enregistrer(capteur: String, reading: GlucoseReading): Boolean {
        val nouvelle = dao.inserer(
            LectureEntity(
                capteur = capteur,
                valeurMgDl = reading.valueMgDl,
                tendance = reading.trend,
                deltaMgDl = reading.deltaMgDl,
                horodatageEpochMs = reading.timestampEpochMs,
            ),
        ) != -1L
        // Mémoire bornée : ~288 lectures/jour, on ne garde que les 30 derniers jours.
        if (nouvelle) dao.effacerAvant(nowEpochMs() - CONSERVATION_MS)
        return nouvelle
    }

    companion object {
        const val CONSERVATION_MS = 30L * 24 * 60 * 60 * 1000
    }
}
