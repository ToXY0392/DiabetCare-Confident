package fr.diabetcare.confident.core.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import fr.diabetcare.confident.core.model.Consentement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Journal des consentements : on ajoute, on n'écrase jamais. */
@Entity(tableName = "consentement")
data class ConsentementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val versionAvertissements: Int,
    val accepteLeEpochMs: Long,
)

@Dao
interface ConsentementDao {
    @Insert
    suspend fun inserer(entity: ConsentementEntity)

    @Query("SELECT * FROM consentement ORDER BY id DESC LIMIT 1")
    fun dernier(): Flow<ConsentementEntity?>
}

class ConsentementRepository(private val dao: ConsentementDao) {
    val dernier: Flow<Consentement?> = dao.dernier().map { e ->
        e?.let { Consentement(it.versionAvertissements, it.accepteLeEpochMs) }
    }

    suspend fun enregistrer(consentement: Consentement) =
        dao.inserer(ConsentementEntity(
            versionAvertissements = consentement.versionAvertissements,
            accepteLeEpochMs = consentement.accepteLeEpochMs,
        ))
}
