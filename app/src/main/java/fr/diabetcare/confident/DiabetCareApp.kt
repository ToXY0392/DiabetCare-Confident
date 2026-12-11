package fr.diabetcare.confident

import android.app.Application
import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import fr.diabetcare.confident.core.data.AppDatabase
import fr.diabetcare.confident.core.data.ConsentementRepository
import fr.diabetcare.confident.core.data.LectureRepository
import fr.diabetcare.confident.core.data.ParametresPdmRepository
import fr.diabetcare.confident.core.security.DatabaseKeyManager
import fr.diabetcare.confident.feature.cgmbridge.G7CompanionListener
import fr.diabetcare.confident.feature.meal.BaseAliments
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class DiabetCareApp : Application() {
    @Inject lateinit var lectures: LectureRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Mode compagnon G7 : écoute seule, lectures stockées dans la base chiffrée. */
    private val ecouteCapteur by lazy {
        G7CompanionListener(this) { capteur, lecture ->
            scope.launch { lectures.enregistrer(capteur, lecture) }
        }
    }

    /** Idempotent. À appeler seulement après consentement et permission Bluetooth accordée. */
    fun demarrerEcouteCapteur() = ecouteCapteur.start()
}

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        AppDatabase.ouvrir(context, DatabaseKeyManager(context))

    @Provides
    fun consentementRepository(db: AppDatabase) = ConsentementRepository(db.consentementDao())

    @Provides
    fun lectureRepository(db: AppDatabase) = LectureRepository(db.lectureDao())

    @Provides
    fun parametresPdmRepository(db: AppDatabase) = ParametresPdmRepository(db.parametresPdmDao())

    /** Table Ciqual embarquée (~190 Ko), chargée une fois. */
    @Provides
    @Singleton
    fun baseAliments(@ApplicationContext context: Context): BaseAliments =
        context.assets.open(BaseAliments.FICHIER).reader().use(BaseAliments::depuisCsv)
}
