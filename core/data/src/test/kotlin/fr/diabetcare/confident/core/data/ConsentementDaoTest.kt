package fr.diabetcare.confident.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import fr.diabetcare.confident.core.model.Consentement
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

/** SQLCipher (natif) indisponible sous Robolectric : DAO testé sur Room en mémoire. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConsentementDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: ConsentementRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ConsentementRepository(db.consentementDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun aucunConsentement_retourneNull() = runBlocking {
        assertNull(repo.dernier.first())
    }

    @Test
    fun dernierConsentement_estLePlusRecent() = runBlocking {
        repo.enregistrer(Consentement(1, 1_000))
        repo.enregistrer(Consentement(2, 2_000))
        assertEquals(Consentement(2, 2_000), repo.dernier.first())
    }
}
