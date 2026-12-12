package fr.diabetcare.confident.core.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfilDaoTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase
    private lateinit var repo: ProfilRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = ProfilRepository(db.profilDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun sansPrenom_null() = runBlocking {
        assertNull(repo.prenom.first())
    }

    @Test
    fun prenom_enregistreSansEspaces_etRemplace() = runBlocking {
        repo.enregistrerPrenom("  Alex ")
        assertEquals("Alex", repo.prenom.first())
        repo.enregistrerPrenom("Sam")
        assertEquals("Sam", repo.prenom.first())
    }

    @Test
    fun migration4vers5_ajouteLeProfil() = runBlocking {
        db.close()
        val nom = "migration-profil.db"
        context.deleteDatabase(nom)
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(nom), null).use { v4 ->
            v4.execSQL(
                "CREATE TABLE `consentement` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`versionAvertissements` INTEGER NOT NULL, `accepteLeEpochMs` INTEGER NOT NULL)",
            )
            v4.execSQL(
                "CREATE TABLE `lecture` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`capteur` TEXT NOT NULL, `valeurMgDl` INTEGER NOT NULL, `tendance` TEXT NOT NULL, " +
                    "`deltaMgDl` INTEGER NOT NULL, `horodatageEpochMs` INTEGER NOT NULL)",
            )
            v4.execSQL(
                "CREATE UNIQUE INDEX `index_lecture_capteur_horodatageEpochMs` " +
                    "ON `lecture` (`capteur`, `horodatageEpochMs`)",
            )
            v4.execSQL(
                "CREATE TABLE `parametres_pdm` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`unite` TEXT NOT NULL, `ratioIG` TEXT NOT NULL, `facteurCorrection` TEXT NOT NULL, " +
                    "`glycemieCible` TEXT NOT NULL, `corrigerAuDessusDe` TEXT NOT NULL, " +
                    "`dureeActionInsulineHeures` REAL NOT NULL, `bolusMaxU` REAL NOT NULL, " +
                    "`source` TEXT NOT NULL, `valideLeEpochMs` INTEGER NOT NULL)",
            )
            v4.execSQL(
                "CREATE TABLE `repas` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`codeAliment` INTEGER NOT NULL, `grammes` REAL NOT NULL, `glucides` INTEGER NOT NULL, " +
                    "`horodatageEpochMs` INTEGER NOT NULL)",
            )
            v4.execSQL("INSERT INTO repas (codeAliment, grammes, glucides, horodatageEpochMs) VALUES (4004, 45, 23, 1000)")
            v4.version = 4
        }

        db = Room.databaseBuilder(context, AppDatabase::class.java, nom)
            .addMigrations(AppDatabase.MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()

        repo = ProfilRepository(db.profilDao())
        assertNull(repo.prenom.first())
        repo.enregistrerPrenom("Alex")
        assertEquals("Alex", repo.prenom.first())
    }
}
