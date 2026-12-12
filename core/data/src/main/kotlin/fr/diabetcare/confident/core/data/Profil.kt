package fr.diabetcare.confident.core.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Profil : une seule ligne (id = 1). Le prénom sert à se parler normalement. */
@Entity(tableName = "profil")
data class ProfilEntity(
    @PrimaryKey val id: Int = 1,
    val prenom: String,
)

@Dao
interface ProfilDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enregistrer(entity: ProfilEntity)

    @Query("SELECT * FROM profil WHERE id = 1")
    fun profil(): Flow<ProfilEntity?>
}

class ProfilRepository(private val dao: ProfilDao) {
    /** null tant que le prénom n'a pas été donné. */
    val prenom: Flow<String?> = dao.profil().map { it?.prenom }

    suspend fun enregistrerPrenom(prenom: String) = dao.enregistrer(ProfilEntity(prenom = prenom.trim()))
}
