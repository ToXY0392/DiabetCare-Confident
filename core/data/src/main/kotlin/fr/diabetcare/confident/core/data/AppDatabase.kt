package fr.diabetcare.confident.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import fr.diabetcare.confident.core.security.DatabaseKeyManager
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(entities = [ConsentementEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun consentementDao(): ConsentementDao

    companion object {
        const val NAME = "diabetcare.db"

        /** Base chiffrée SQLCipher, clé protégée par l'Android Keystore. */
        fun ouvrir(context: Context, keyManager: DatabaseKeyManager): AppDatabase {
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .openHelperFactory(SupportOpenHelperFactory(keyManager.passphrase()))
                .build()
        }

        /** Effacement total : fichier de base + clé. Fermer la base avant l'appel. */
        fun effacerToutesLesDonnees(context: Context, keyManager: DatabaseKeyManager) {
            context.deleteDatabase(NAME)
            keyManager.supprimer()
        }
    }
}
