package fr.diabetcare.confident.veille

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import fr.diabetcare.confident.MainActivity
import fr.diabetcare.confident.core.data.LectureRepository
import fr.diabetcare.confident.feature.cgmbridge.CompanionSensorLink
import fr.diabetcare.confident.feature.cgmbridge.G7CompanionListener
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Écoute du G7 même app fermée : service au premier plan, avec la notification discrète qu'Android impose.
 * Écoute seule (mode compagnon) : l'app Dexcom garde le capteur.
 */
@AndroidEntryPoint
class VeilleCapteurService : Service() {
    @Inject lateinit var lectures: LectureRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ecoute by lazy {
        G7CompanionListener(this) { capteur, lecture ->
            scope.launch {
                if (lectures.enregistrer(capteur, lecture)) AlerteGlycemieNotif.traiter(this@VeilleCapteurService, lecture)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Sans BLUETOOTH_CONNECT, Android refuse un service « appareil connecté » : on s'arrête proprement.
        if (!CompanionSensorLink.hasConnectPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )
        ecoute.start()
        return START_STICKY
    }

    override fun onDestroy() {
        ecoute.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification(): Notification {
        val gestionnaire = getSystemService(NotificationManager::class.java)
        gestionnaire.createNotificationChannel(
            NotificationChannel(CANAL, "Veille du capteur", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Indique que l'app écoute ton capteur G7."
                setShowBadge(false)
            },
        )
        val ouvrir = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setContentTitle("DiabetCare veille sur ton capteur")
            .setContentIntent(ouvrir)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    companion object {
        private const val CANAL = "veille_capteur"
        private const val NOTIFICATION_ID = 1

        /** Idempotent. À appeler seulement après consentement ; vérifie lui-même la permission Bluetooth. */
        fun demarrer(context: Context) {
            if (!CompanionSensorLink.hasConnectPermission(context)) return
            ContextCompat.startForegroundService(context, Intent(context, VeilleCapteurService::class.java))
        }
    }
}
