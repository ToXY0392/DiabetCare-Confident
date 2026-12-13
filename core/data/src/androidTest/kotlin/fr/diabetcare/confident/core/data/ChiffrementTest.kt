package fr.diabetcare.confident.core.data

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import fr.diabetcare.confident.core.model.Consentement
import fr.diabetcare.confident.core.security.DatabaseKeyManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

/** Sur appareil : le fichier de base ne doit pas être lisible sans la clé. */
class ChiffrementTest {
    @Test
    fun fichierIllisibleSansCle() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val keyManager = DatabaseKeyManager(context)
        AppDatabase.effacerToutesLesDonnees(context, keyManager)

        val db = AppDatabase.ouvrir(context, keyManager)
        ConsentementRepository(db.consentementDao()).enregistrer(Consentement(1, 1_000))
        db.close()

        val fichier = context.getDatabasePath(AppDatabase.NAME)
        val entete = fichier.inputStream().use { it.readNBytes(16) }
        assertFalse(String(entete).startsWith("SQLite format 3"))
        assertThrows(Exception::class.java) {
            SQLiteDatabase.openDatabase(fichier.path, null, SQLiteDatabase.OPEN_READONLY)
                .rawQuery("SELECT * FROM consentement", null).use { it.count }
        }

        AppDatabase.effacerToutesLesDonnees(context, keyManager)
    }
}
