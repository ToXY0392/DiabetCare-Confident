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

    @Query("SELECT codeAliment FROM repas GROUP BY codeAliment ORDER BY COUNT(*) DESC, MAX(id) DESC LIMIT 1")
    suspend fun plusFrequent(): Int?
}

class RepasRepository(private val dao: RepasDao, private val horloge: () -> Long = System::currentTimeMillis) {
    suspend fun noter(codeAliment: Int, grammes: Double, glucides: Int) =
        dao.inserer(RepasEntity(codeAliment = codeAliment, grammes = grammes, glucides = glucides, horodatageEpochMs = horloge()))

    suspend fun habitudes() = Habitudes(
        derniersPoids = dao.derniersPoids().associate { it.codeAliment to it.grammes },
        habituel = dao.plusFrequent(),
    )
}
