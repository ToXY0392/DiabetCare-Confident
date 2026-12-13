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
import fr.diabetcare.confident.core.data.ProfilRepository
import fr.diabetcare.confident.core.data.RepasRepository
import fr.diabetcare.confident.core.security.DatabaseKeyManager
import fr.diabetcare.confident.feature.llm.Comprehension
import fr.diabetcare.confident.feature.llm.GemmaComprehension
import fr.diabetcare.confident.feature.llm.MoteurGemma
import fr.diabetcare.confident.feature.meal.BaseAliments
import fr.diabetcare.confident.veille.VeilleCapteurService
import javax.inject.Singleton

@HiltAndroidApp
class DiabetCareApp : Application() {
    /** Idempotent. À appeler seulement après consentement ; l'écoute continue app fermée (service). */
    fun demarrerEcouteCapteur() = VeilleCapteurService.demarrer(this)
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
    fun profilRepository(db: AppDatabase) = ProfilRepository(db.profilDao())

    @Provides
    fun lectureRepository(db: AppDatabase) = LectureRepository(db.lectureDao())

    @Provides
    fun parametresPdmRepository(db: AppDatabase) = ParametresPdmRepository(db.parametresPdmDao())

    @Provides
    fun repasRepository(db: AppDatabase) = RepasRepository(db.repasDao())

    /** Gemma 4 E2B local : chargé une fois, dès l'ouverture de la conversation, si le fichier du modèle est présent. */
    @Provides
    @Singleton
    fun moteurGemma(@ApplicationContext context: Context) = MoteurGemma(context)

    /** Gemma découpe la phrase en aliments ; l'assistant vérifie chacun dans la base. */
    @Provides
    @Singleton
    fun comprehension(moteur: MoteurGemma): Comprehension = GemmaComprehension(moteur)

    /** Ciqual (~190 Ko) + produits de marque Open Food Facts (~3,8 Mo) + boissons sourcées, embarqués, chargés une fois. */
    @Provides
    @Singleton
    fun baseAliments(@ApplicationContext context: Context): BaseAliments = BaseAliments(
        listOf(BaseAliments.FICHIER, BaseAliments.FICHIER_MARQUES, BaseAliments.FICHIER_BOISSONS).flatMap { fichier ->
            context.assets.open(fichier).reader().use(BaseAliments::lireCsv)
        },
    )
}
