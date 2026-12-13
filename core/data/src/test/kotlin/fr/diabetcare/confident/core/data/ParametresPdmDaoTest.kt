package fr.diabetcare.confident.core.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import fr.diabetcare.confident.core.model.ParametresPdm
import fr.diabetcare.confident.core.model.Segment
import fr.diabetcare.confident.core.model.SourceParametres
import fr.diabetcare.confident.core.model.UniteGlycemie
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Valeurs fictives uniquement : aucun réglage réel dans ce dépôt public. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ParametresPdmDaoTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase
    private lateinit var repo: ParametresPdmRepository

    private fun parametres(valideLe: Long, bolusMax: Double = 10.0) = ParametresPdm(
        unite = UniteGlycemie.MMOL_L,
        ratioIG = listOf(Segment(0, 12.0), Segment(360, 8.5)),
        facteurCorrection = listOf(Segment(0, 45.0)),
        glycemieCible = listOf(Segment(0, 120.0)),
        corrigerAuDessusDe = listOf(Segment(0, 150.0), Segment(1320, 160.0)),
        dureeActionInsulineHeures = 3.5,
        bolusMaxU = bolusMax,
        source = SourceParametres.SCAN,
        valideLeEpochMs = valideLe,
    )

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = ParametresPdmRepository(db.parametresPdmDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun aucunParametre_retourneNull() = runBlocking {
        assertNull(repo.derniers.first())
    }

    @Test
    fun allerRetour_conserveToutesLesValeurs() = runBlocking {
        val p = parametres(1000)
        repo.enregistrer(p)
        assertEquals(p, repo.derniers.first())
    }

    @Test
    fun derniereValidation_faitFoi() = runBlocking {
        repo.enregistrer(parametres(1000, bolusMax = 10.0))
        repo.enregistrer(parametres(2000, bolusMax = 8.0))
        assertEquals(8.0, repo.derniers.first()!!.bolusMaxU, 0.0)
    }

    @Test
    fun migration2vers3_conserveLesLectures() = runBlocking {
        db.close()
        val nom = "migration-2-3-test.db"
        context.deleteDatabase(nom)
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(nom), null).use { v2 ->
            v2.execSQL(
                "CREATE TABLE `consentement` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`versionAvertissements` INTEGER NOT NULL, `accepteLeEpochMs` INTEGER NOT NULL)",
            )
            v2.execSQL(
                "CREATE TABLE `lecture` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`capteur` TEXT NOT NULL, `valeurMgDl` INTEGER NOT NULL, `tendance` TEXT NOT NULL, " +
                    "`deltaMgDl` INTEGER NOT NULL, `horodatageEpochMs` INTEGER NOT NULL)",
            )
            v2.execSQL(
                "CREATE UNIQUE INDEX `index_lecture_capteur_horodatageEpochMs` " +
                    "ON `lecture` (`capteur`, `horodatageEpochMs`)",
            )
            v2.execSQL(
                "INSERT INTO lecture (capteur, valeurMgDl, tendance, deltaMgDl, horodatageEpochMs) " +
                    "VALUES ('DXCA', 123, 'FLAT', 0, 5000)",
            )
            v2.version = 2
        }

        db = Room.databaseBuilder(context, AppDatabase::class.java, nom)
            .addMigrations(AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()

        assertEquals(1, db.lectureDao().nombre())
        repo = ParametresPdmRepository(db.parametresPdmDao())
        repo.enregistrer(parametres(1000))
        assertTrue(repo.derniers.first() != null)
    }
}
