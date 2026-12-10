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
import fr.diabetcare.confident.core.security.DatabaseKeyManager
import javax.inject.Singleton

@HiltAndroidApp
class DiabetCareApp : Application()

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        AppDatabase.ouvrir(context, DatabaseKeyManager(context))

    @Provides
    fun consentementRepository(db: AppDatabase) = ConsentementRepository(db.consentementDao())
}
