package fr.diabetcare.confident.veille

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import fr.diabetcare.confident.MainActivity
import fr.diabetcare.confident.core.data.RepasRepository
import fr.diabetcare.confident.feature.assistant.HeuresRepas
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Seul message que l'assistant envoie de lui-même : un petit rappel avant une heure de repas apprise.
 * Au plus un par créneau, jamais si un repas vient d'être noté, coupable dans l'app.
 */
object RappelRepas {
    private const val PREFS = "reglages"
    private const val CLE_ACTIF = "rappels_repas"
    private const val CANAL = "rappels_repas"
    private const val NOTIF_ID = 2
    private const val FENETRE_MS = 10 * 60_000L
    /** Un repas noté dans ces 2 h couvre déjà le créneau. */
    private const val DEJA_MANGE_MS = 2 * 60 * 60_000L

    fun actif(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(CLE_ACTIF, true)

    fun regler(context: Context, actif: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(CLE_ACTIF, actif).apply()

    /** (Re)programme le prochain rappel d'après les habitudes ; annule s'il n'y a rien d'appris ou si c'est coupé. */
    suspend fun planifier(context: Context, repas: RepasRepository) {
        val alarmes = context.getSystemService(AlarmManager::class.java)
        val intent = intentionRappel(context)
        alarmes.cancel(intent)
        if (!actif(context)) return
        val zone = ZoneId.systemDefault()
        val maintenant = ZonedDateTime.now(zone)
        val minute = HeuresRepas.prochainRappel(
            HeuresRepas.apprendre(repas.horodatagesRecents(), zone),
            maintenant.hour * 60 + maintenant.minute,
        ) ?: return
        var quand = ZonedDateTime.of(LocalDate.now(zone), LocalTime.of(minute / 60, minute % 60), zone)
        if (!quand.isAfter(maintenant)) quand = quand.plusDays(1)
        // Alarme non exacte : aucune permission spéciale, une fenêtre de 10 min suffit.
        alarmes.setWindow(AlarmManager.RTC_WAKEUP, quand.toInstant().toEpochMilli(), FENETRE_MS, intent)
    }

    internal suspend fun declencher(context: Context, repas: RepasRepository) {
        if (actif(context) && !repas.repasDepuis(DEJA_MANGE_MS) && peutNotifier(context)) afficher(context)
        planifier(context, repas)
    }

    private fun peutNotifier(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun afficher(context: Context) {
        val gestionnaire = context.getSystemService(NotificationManager::class.java)
        gestionnaire.createNotificationChannel(
            NotificationChannel(CANAL, "Rappels de repas", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val texte = listOf(
            "C'est bientôt l'heure de manger 🙂 Tu prévois quoi ?",
            "Petite pause repas bientôt ? Dis-moi ce que tu comptes manger, je t'aide pour les glucides.",
        ).random(Random.Default)
        val ouvrir = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        gestionnaire.notify(
            NOTIF_ID,
            NotificationCompat.Builder(context, CANAL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentText(texte)
                .setStyle(NotificationCompat.BigTextStyle().bigText(texte))
                .setContentIntent(ouvrir)
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun intentionRappel(context: Context) = PendingIntent.getBroadcast(
        context, 0, Intent(context, RappelRepasReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
    )
}

@AndroidEntryPoint
class RappelRepasReceiver : BroadcastReceiver() {
    @Inject lateinit var repas: RepasRepository

    override fun onReceive(context: Context, intent: Intent) {
        val enCours = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                RappelRepas.declencher(context, repas)
            } finally {
                enCours.finish()
            }
        }
    }
}
