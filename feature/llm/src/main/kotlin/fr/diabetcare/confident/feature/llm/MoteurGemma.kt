package fr.diabetcare.confident.feature.llm

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Gemma 4 E2B en local (LiteRT-LM). Le modèle est un fichier dans le dossier privé de l'app ([FICHIER_MODELE]) ;
 * absent ou en erreur : null, l'app fait sans. Rien n'est envoyé hors du téléphone.
 */
class MoteurGemma(private val context: Context) {
    private val verrou = Mutex()
    private var moteur: Engine? = null
    private var indisponible = false

    /** Charge le modèle à l'avance (plusieurs secondes), pour que la première phrase ne l'attende pas. */
    suspend fun prechauffer() {
        withContext(Dispatchers.Default) { verrou.withLock { moteur() } }
    }

    /** Une réponse de Gemma à [texte] sous la consigne [consigne] ; null si le modèle manque ou échoue. */
    suspend fun generer(consigne: String, texte: String): String? = withContext(Dispatchers.Default) {
        verrou.withLock {
            val engine = moteur() ?: return@withLock null
            runCatching {
                engine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(consigne),
                        // Peu de hasard : mêmes réponses d'une fois à l'autre.
                        samplerConfig = SamplerConfig(20, 0.9, 0.2, 0),
                        maxOutputToken = 160,
                    ),
                ).use { conversation ->
                    conversation.sendMessage(texte).contents.contents
                        .filterIsInstance<Content.Text>().joinToString("") { it.text }.trim()
                }
            }.onFailure { Log.w(TAG, "génération impossible", it) }.getOrNull()
        }
    }

    /** Chargement unique, seulement si le fichier du modèle est présent. */
    private fun moteur(): Engine? {
        moteur?.let { return it }
        if (indisponible) return null
        val fichier = File(context.filesDir, FICHIER_MODELE)
        if (!fichier.isFile) return null
        return runCatching {
            Engine(EngineConfig(fichier.path, Backend.CPU(null, null), cacheDir = context.cacheDir.path)).also { it.initialize() }
        }.onFailure {
            indisponible = true
            Log.w(TAG, "modèle non chargé", it)
        }.getOrNull()?.also { moteur = it }
    }

    companion object {
        /** À copier dans le dossier privé de l'app (adb, pour l'instant). */
        const val FICHIER_MODELE = "gemma-4-E2B-it.litertlm"
        private const val TAG = "MoteurGemma"
    }
}
