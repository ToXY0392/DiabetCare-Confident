package fr.diabetcare.confident.core.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import fr.diabetcare.confident.core.model.ParametresPdm
import fr.diabetcare.confident.core.model.Segment
import fr.diabetcare.confident.core.model.SourceParametres
import fr.diabetcare.confident.core.model.UniteGlycemie
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Journal des paramètres validés : chaque validation ajoute une ligne, la dernière fait foi. */
@Entity(tableName = "parametres_pdm")
data class ParametresPdmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unite: String,
    /** Segments encodés « debutMinutes=valeur;… ». */
    val ratioIG: String,
    val facteurCorrection: String,
    val glycemieCible: String,
    val corrigerAuDessusDe: String,
    val dureeActionInsulineHeures: Double,
    val bolusMaxU: Double,
    val source: String,
    val valideLeEpochMs: Long,
)

@Dao
interface ParametresPdmDao {
    @Insert
    suspend fun inserer(entity: ParametresPdmEntity)

    @Query("SELECT * FROM parametres_pdm ORDER BY id DESC LIMIT 1")
    fun derniers(): Flow<ParametresPdmEntity?>
}

class ParametresPdmRepository(private val dao: ParametresPdmDao) {
    val derniers: Flow<ParametresPdm?> = dao.derniers().map { it?.versModele() }

    suspend fun enregistrer(p: ParametresPdm) = dao.inserer(
        ParametresPdmEntity(
            unite = p.unite.name,
            ratioIG = encoder(p.ratioIG),
            facteurCorrection = encoder(p.facteurCorrection),
            glycemieCible = encoder(p.glycemieCible),
            corrigerAuDessusDe = encoder(p.corrigerAuDessusDe),
            dureeActionInsulineHeures = p.dureeActionInsulineHeures,
            bolusMaxU = p.bolusMaxU,
            source = p.source.name,
            valideLeEpochMs = p.valideLeEpochMs,
        ),
    )

    private fun ParametresPdmEntity.versModele() = ParametresPdm(
        unite = UniteGlycemie.valueOf(unite),
        ratioIG = decoder(ratioIG),
        facteurCorrection = decoder(facteurCorrection),
        glycemieCible = decoder(glycemieCible),
        corrigerAuDessusDe = decoder(corrigerAuDessusDe),
        dureeActionInsulineHeures = dureeActionInsulineHeures,
        bolusMaxU = bolusMaxU,
        source = SourceParametres.valueOf(source),
        valideLeEpochMs = valideLeEpochMs,
    )

    private fun encoder(segments: List<Segment>) =
        segments.joinToString(";") { "${it.debutMinutes}=${it.valeur}" }

    private fun decoder(texte: String) = texte.split(";").filter { it.isNotEmpty() }.map {
        val (debut, valeur) = it.split("=")
        Segment(debut.toInt(), valeur.toDouble())
    }
}
