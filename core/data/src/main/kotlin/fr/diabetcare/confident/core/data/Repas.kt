package fr.diabetcare.confident.core.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import fr.diabetcare.confident.core.model.Habitudes

/** Repas calculé par l'assistant, gardé pour proposer « comme la dernière fois » et « comme d'hab ». */
@Entity(tableName = "repas")
data class RepasEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Code Ciqual. */
    val codeAliment: Int,
    val grammes: Double,
    val glucides: Int,
    val horodatageEpochMs: Long,
)

data class PoidsParAliment(val codeAliment: Int, val grammes: Double)

@Dao
interface RepasDao {
    @Insert
    suspend fun inserer(entity: RepasEntity)

    @Query("SELECT codeAliment, grammes FROM repas WHERE id IN (SELECT MAX(id) FROM repas GROUP BY codeAliment)")
    suspend fun derniersPoids(): List<PoidsParAliment>

    /** Efface les repas anciens, sauf le dernier de chaque aliment (pour « comme la dernière fois »). */
    @Query(
        "DELETE FROM repas WHERE horodatageEpochMs < :limiteEpochMs " +
            "AND id NOT IN (SELECT MAX(id) FROM repas GROUP BY codeAliment)",
    )
    suspend fun effacerAvant(limiteEpochMs: Long)

    @Query("SELECT COUNT(*) FROM repas")
    suspend fun nombre(): Int

    @Query("SELECT codeAliment FROM repas GROUP BY codeAliment ORDER BY COUNT(*) DESC, MAX(id) DESC LIMIT 1")
    suspend fun plusFrequent(): Int?
}

class RepasRepository(private val dao: RepasDao, private val horloge: () -> Long = System::currentTimeMillis) {
    suspend fun noter(codeAliment: Int, grammes: Double, glucides: Int) {
        val maintenant = horloge()
        dao.inserer(RepasEntity(codeAliment = codeAliment, grammes = grammes, glucides = glucides, horodatageEpochMs = maintenant))
        // Mémoire bornée : 90 jours, plus le dernier repas de chaque aliment.
        dao.effacerAvant(maintenant - CONSERVATION_MS)
    }

    companion object {
        const val CONSERVATION_MS = 90L * 24 * 60 * 60 * 1000
    }

    suspend fun habitudes() = Habitudes(
        derniersPoids = dao.derniersPoids().associate { it.codeAliment to it.grammes },
        habituel = dao.plusFrequent(),
    )
}
