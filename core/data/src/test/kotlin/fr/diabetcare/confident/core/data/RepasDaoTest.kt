package fr.diabetcare.confident.core.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import fr.diabetcare.confident.core.model.Habitudes
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Valeurs fictives uniquement. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepasDaoTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase
    private lateinit var repo: RepasRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = RepasRepository(db.repasDao()) { 1000L }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun aucunRepas_habitudesVides() = runBlocking {
        assertEquals(Habitudes(), repo.habitudes())
    }

    @Test
    fun dernierPoidsParAliment_etPlusFrequent() = runBlocking {
        repo.noter(4004, 45.0, 23)
        repo.noter(4004, 150.0, 77)
        repo.noter(18018, 330.0, 35)
        val h = repo.habitudes()
        assertEquals(mapOf(4004 to 150.0, 18018 to 330.0), h.derniersPoids)
        assertEquals(4004, h.habituel)
    }

    @Test
    fun egalite_leplusRecentGagne() = runBlocking {
        repo.noter(4004, 45.0, 23)
        repo.noter(18018, 330.0, 35)
        assertEquals(18018, repo.habitudes().habituel)
    }

    @Test
    fun memoireBornee_anciensEffacesSaufDernierParAliment() = runBlocking {
        var t = 0L
        repo = RepasRepository(db.repasDao()) { t }
        repo.noter(4004, 45.0, 23)
        repo.noter(4004, 150.0, 77)
        repo.noter(18018, 330.0, 35)
        t = RepasRepository.CONSERVATION_MS + 1
        repo.noter(7001, 60.0, 30)
        // Le 45 g de chips disparaît ; restent le dernier des chips, le cola et le pain.
        assertEquals(3, db.repasDao().nombre())
        assertEquals(mapOf(4004 to 150.0, 18018 to 330.0, 7001 to 60.0), repo.habitudes().derniersPoids)
    }

    @Test
    fun repasRecents_ignoreLeFuturEtLeTropVieux() = runBlocking {
        var t = 10L * 24 * 60 * 60 * 1000
        repo = RepasRepository(db.repasDao()) { t }
        repo.noter(4004, 45.0, 23)
        t -= 60 * 60_000L // horloge reculée d'1 h : le repas est « dans le futur »
        assertEquals(false, repo.repasDepuis(2 * 60 * 60_000L))
        assertEquals(emptyList<Long>(), repo.horodatagesRecents())
        t += 2 * 60 * 60_000L
        assertEquals(true, repo.repasDepuis(2 * 60 * 60_000L))
        assertEquals(1, repo.horodatagesRecents().size)
    }

    @Test
    fun migration3vers4_ajouteLaTableRepas() = runBlocking {
        db.close()
        val nom = "migration-3-4-test.db"
        context.deleteDatabase(nom)
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(nom), null).use { v3 ->
            v3.execSQL(
                "CREATE TABLE `consentement` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`versionAvertissements` INTEGER NOT NULL, `accepteLeEpochMs` INTEGER NOT NULL)",
            )
            v3.execSQL("INSERT INTO consentement (versionAvertissements, accepteLeEpochMs) VALUES (1, 5000)")
            v3.execSQL(
                "CREATE TABLE `lecture` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`capteur` TEXT NOT NULL, `valeurMgDl` INTEGER NOT NULL, `tendance` TEXT NOT NULL, " +
                    "`deltaMgDl` INTEGER NOT NULL, `horodatageEpochMs` INTEGER NOT NULL)",
            )
            v3.execSQL(
                "CREATE UNIQUE INDEX `index_lecture_capteur_horodatageEpochMs` " +
                    "ON `lecture` (`capteur`, `horodatageEpochMs`)",
            )
            v3.execSQL(
                "INSERT INTO lecture (capteur, valeurMgDl, tendance, deltaMgDl, horodatageEpochMs) " +
                    "VALUES ('DXCA', 123, 'FLAT', 0, 5000)",
            )
            v3.execSQL(
                "CREATE TABLE `parametres_pdm` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`unite` TEXT NOT NULL, `ratioIG` TEXT NOT NULL, `facteurCorrection` TEXT NOT NULL, " +
                    "`glycemieCible` TEXT NOT NULL, `corrigerAuDessusDe` TEXT NOT NULL, " +
                    "`dureeActionInsulineHeures` REAL NOT NULL, `bolusMaxU` REAL NOT NULL, " +
                    "`source` TEXT NOT NULL, `valideLeEpochMs` INTEGER NOT NULL)",
            )
            v3.version = 3
        }

        db = Room.databaseBuilder(context, AppDatabase::class.java, nom)
            .addMigrations(AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()

        assertEquals(1, db.lectureDao().nombre())
        repo = RepasRepository(db.repasDao()) { 1000L }
        repo.noter(4004, 45.0, 23)
        assertEquals(4004, repo.habitudes().habituel)
    }
}
