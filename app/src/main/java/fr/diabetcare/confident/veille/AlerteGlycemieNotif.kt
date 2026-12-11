package fr.diabetcare.confident.veille

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import fr.diabetcare.confident.MainActivity
import fr.diabetcare.confident.core.model.GlucoseReading
import fr.diabetcare.confident.feature.context.AlertesGlycemie
import fr.diabetcare.confident.feature.context.EtatAlerte

/** Passe chaque nouvelle lecture G7 aux règles d'alerte ; l'état d'épisode survit à l'arrêt de l'app. */
object AlerteGlycemieNotif {
    private const val PREFS = "reglages"
    private const val CLE_ETAT = "alerte_glycemie_etat"
    private const val CANAL = "alertes_glycemie"
    private const val NOTIF_ID = 3
    /** Lectures rattrapées après une coupure : trop vieilles pour mériter une alerte. */
    private const val FRAICHEUR_MS = 10 * 60_000L

    fun traiter(context: Context, lecture: GlucoseReading, maintenantMs: Long = System.currentTimeMillis()) {
        if (maintenantMs - lecture.timestampEpochMs > FRAICHEUR_MS) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val etat = EtatAlerte.valueOf(prefs.getString(CLE_ETAT, EtatAlerte.AUCUN.name)!!)
        val (alerte, nouvelEtat) = AlertesGlycemie.evaluer(lecture.valueMgDl, lecture.trend, etat)
        if (nouvelEtat != etat) prefs.edit().putString(CLE_ETAT, nouvelEtat.name).apply()
        if (alerte == null || !peutNotifier(context)) return
        afficher(context, AlertesGlycemie.message(alerte, lecture.valueMgDl))
    }

    private fun peutNotifier(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun afficher(context: Context, texte: String) {
        val gestionnaire = context.getSystemService(NotificationManager::class.java)
        gestionnaire.createNotificationChannel(
            NotificationChannel(CANAL, "Glycémie qui bouge vite", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val ouvrir = PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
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
}
