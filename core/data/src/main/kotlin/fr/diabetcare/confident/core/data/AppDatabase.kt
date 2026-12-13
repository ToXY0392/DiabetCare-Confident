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
    entities = [ConsentementEntity::class, LectureEntity::class, ParametresPdmEntity::class, RepasEntity::class, ProfilEntity::class],
    version = 5,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun consentementDao(): ConsentementDao
    abstract fun lectureDao(): LectureDao
    abstract fun parametresPdmDao(): ParametresPdmDao
    abstract fun repasDao(): RepasDao
    abstract fun profilDao(): ProfilDao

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

        /** v3 → v4 : ajout de l'historique des repas. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `repas` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`codeAliment` INTEGER NOT NULL, `grammes` REAL NOT NULL, `glucides` INTEGER NOT NULL, " +
                        "`horodatageEpochMs` INTEGER NOT NULL)",
                )
            }
        }

        /** v4 → v5 : ajout du profil (prénom). */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `profil` (`id` INTEGER NOT NULL, `prenom` TEXT NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
            }
        }

        /** Base chiffrée SQLCipher, clé protégée par l'Android Keystore. */
        fun ouvrir(context: Context, keyManager: DatabaseKeyManager): AppDatabase {
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .openHelperFactory(SupportOpenHelperFactory(keyManager.passphrase()))
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
        }

        /** Effacement total : fichier de base + clé. Fermer la base avant l'appel. */
        fun effacerToutesLesDonnees(context: Context, keyManager: DatabaseKeyManager) {
            context.deleteDatabase(NAME)
            keyManager.supprimer()
        }
    }
}
