package fr.diabetcare.confident.core.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import fr.diabetcare.confident.core.model.Consentement
import fr.diabetcare.confident.core.model.GlucoseReading
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LectureDaoTest {
    private val now = 1_700_000_000_000L
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase
    private lateinit var repo: LectureRepository

    private fun lecture(valeur: Int, horodatage: Long) = GlucoseReading(valeur, "FLAT", 0, horodatage, stale = false)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = LectureRepository(db.lectureDao(), nowEpochMs = { now })
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun aucuneLecture_retourneNull() = runBlocking {
        assertNull(repo.derniere.first())
    }

    @Test
    fun derniereLecture_estLaPlusRecente() = runBlocking {
        repo.enregistrer("DXCA", lecture(110, now - 10 * 60_000L))
        repo.enregistrer("DXCA", lecture(123, now - 5 * 60_000L))
        val derniere = repo.derniere.first()!!
        assertEquals(123, derniere.valueMgDl)
        assertFalse(derniere.stale)
    }

    @Test
    fun doublon_ignore() = runBlocking {
        assertTrue(repo.enregistrer("DXCA", lecture(123, now)))
        assertFalse(repo.enregistrer("DXCA", lecture(123, now)))
        assertEquals(1, db.lectureDao().nombre())
    }

    @Test
    fun lectureAncienne_marqueePerimee() = runBlocking {
        repo.enregistrer("DXCA", lecture(123, now - 20 * 60_000L))
        assertTrue(repo.derniere.first()!!.stale)
    }

    @Test
    fun lectureAffichee_devientAncienneSansNouvelleLecture() = runBlocking {
        var horloge = now
        val repoQuiVieillit = LectureRepository(db.lectureDao(), nowEpochMs = { horloge }, intervalleFraicheurMs = 10)
        repoQuiVieillit.enregistrer("DXCA", lecture(123, now))
        val etats = repoQuiVieillit.derniere
            .onEach { horloge += 20 * 60_000L } // 20 min passent entre deux réévaluations
            .take(2)
            .toList()
        assertEquals(listOf(false, true), etats.map { it!!.stale })
    }

    @Test
    fun migration1vers2_conserveLesConsentements() = runBlocking {
        db.close()
        val nom = "migration-test.db"
        context.deleteDatabase(nom)
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(nom), null).use { v1 ->
            v1.execSQL(
                "CREATE TABLE `consentement` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`versionAvertissements` INTEGER NOT NULL, `accepteLeEpochMs` INTEGER NOT NULL)",
            )
            v1.execSQL("INSERT INTO consentement (versionAvertissements, accepteLeEpochMs) VALUES (1, 1000)")
            v1.version = 1
        }

        db = Room.databaseBuilder(context, AppDatabase::class.java, nom)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()

        assertEquals(Consentement(1, 1000), ConsentementRepository(db.consentementDao()).dernier.first())
        assertTrue(LectureRepository(db.lectureDao()).enregistrer("DXCA", lecture(123, now)))
    }

    @Test
    fun memoireBornee_lecturesDePlusDe30JoursEffacees() = runBlocking {
        repo.enregistrer("DXCA", lecture(100, now - LectureRepository.CONSERVATION_MS - 1))
        repo.enregistrer("DXCA", lecture(110, now - LectureRepository.CONSERVATION_MS + 60_000L))
        repo.enregistrer("DXCA", lecture(120, now))
        assertEquals(2, db.lectureDao().nombre())
    }
}
