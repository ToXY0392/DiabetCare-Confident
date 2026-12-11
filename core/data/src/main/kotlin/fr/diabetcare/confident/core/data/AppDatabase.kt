package fr.diabetcare.confident.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import fr.diabetcare.confident.core.security.DatabaseKeyManager
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [ConsentementEntity::class, LectureEntity::class, ParametresPdmEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun consentementDao(): ConsentementDao
    abstract fun lectureDao(): LectureDao
    abstract fun parametresPdmDao(): ParametresPdmDao

    companion object {
        const val NAME = "diabetcare.db"

        /** v1 → v2 : ajout de la table des lectures CGM, consentements conservés. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `lecture` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`capteur` TEXT NOT NULL, `valeurMgDl` INTEGER NOT NULL, `tendance` TEXT NOT NULL, " +
                        "`deltaMgDl` INTEGER NOT NULL, `horodatageEpochMs` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_lecture_capteur_horodatageEpochMs` " +
                        "ON `lecture` (`capteur`, `horodatageEpochMs`)",
                )
            }
        }

        /** v2 → v3 : ajout du journal des paramètres PDM. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `parametres_pdm` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`unite` TEXT NOT NULL, `ratioIG` TEXT NOT NULL, `facteurCorrection` TEXT NOT NULL, " +
                        "`glycemieCible` TEXT NOT NULL, `corrigerAuDessusDe` TEXT NOT NULL, " +
                        "`dureeActionInsulineHeures` REAL NOT NULL, `bolusMaxU` REAL NOT NULL, " +
                        "`source` TEXT NOT NULL, `valideLeEpochMs` INTEGER NOT NULL)",
                )
            }
        }

        /** Base chiffrée SQLCipher, clé protégée par l'Android Keystore. */
        fun ouvrir(context: Context, keyManager: DatabaseKeyManager): AppDatabase {
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .openHelperFactory(SupportOpenHelperFactory(keyManager.passphrase()))
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
        }

        /** Effacement total : fichier de base + clé. Fermer la base avant l'appel. */
        fun effacerToutesLesDonnees(context: Context, keyManager: DatabaseKeyManager) {
            context.deleteDatabase(NAME)
            keyManager.supprimer()
        }
    }
}
