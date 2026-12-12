package fr.diabetcare.confident.chat

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * Mode vocal : écoute (reconnaissance sur l'appareil uniquement, jamais en ligne) puis lecture de la réponse.
 * Disponible seulement si Android propose la reconnaissance hors ligne en français (Android 12+).
 */
class Voix(private val context: Context) {
    var ecoute by mutableStateOf(false)
        private set
    var parle by mutableStateOf(false)
        private set

    private var reconnaissance: SpeechRecognizer? = null
    private var lecteurPret = false
    private var apresLecture: (() -> Unit)? = null
    private val lecteur: TextToSpeech = TextToSpeech(context) { statut ->
        lecteurPret = statut == TextToSpeech.SUCCESS
        if (lecteurPret) lecteurOk().language = Locale.FRANCE
    }.apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) = finLecture()
            @Deprecated("API")
            override fun onError(id: String?) = finLecture()
        })
    }

    private fun lecteurOk(): TextToSpeech = lecteur

    val disponible: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    /** Écoute une phrase ; [onTexte] reçoit la transcription (rien si silence ou erreur). */
    fun ecouter(onTexte: (String) -> Unit) {
        if (!disponible || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        arreterLecture()
        val r = reconnaissance ?: SpeechRecognizer.createOnDeviceSpeechRecognizer(context).also { reconnaissance = it }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(resultats: Bundle?) {
                ecoute = false
                resultats?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    ?.takeIf { it.isNotBlank() }?.let(onTexte)
            }
            override fun onError(erreur: Int) { ecoute = false }
            override fun onReadyForSpeech(params: Bundle?) { ecoute = true }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rms: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onPartialResults(partiels: Bundle?) = Unit
            override fun onEvent(type: Int, params: Bundle?) = Unit
        })
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true),
        )
        ecoute = true
    }

    fun arreterEcoute() {
        reconnaissance?.cancel()
        ecoute = false
    }

    /** Lit [texte] à voix haute, puis appelle [ensuite] (réécoute). */
    fun lire(texte: String, ensuite: () -> Unit = {}) {
        if (!lecteurPret) return ensuite()
        apresLecture = ensuite
        parle = true
        lecteur.speak(texte, TextToSpeech.QUEUE_FLUSH, null, "reponse")
    }

    fun arreterLecture() {
        apresLecture = null
        lecteur.stop()
        parle = false
    }

    private fun finLecture() {
        parle = false
        val suite = apresLecture
        apresLecture = null
        // Rappel hors du fil principal : la réécoute doit repartir sur le fil principal.
        suite?.let { android.os.Handler(context.mainLooper).post(it) }
    }

    fun liberer() {
        reconnaissance?.destroy()
        lecteur.shutdown()
    }
}

@Composable
fun rememberVoix(): Voix {
    val context = LocalContext.current
    val voix = remember { Voix(context.applicationContext) }
    DisposableEffect(voix) { onDispose { voix.liberer() } }
    return voix
}
