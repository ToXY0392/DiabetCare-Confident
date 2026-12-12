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
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Gemma 4 E2B en local (LiteRT-LM). Le modèle est un fichier dans le dossier privé de l'app
 * ([FICHIER_MODELE]) ; absent, trop lent ou en erreur : null, l'assistant garde sa réponse d'origine.
 * Chaque réponse passe par le [GardeFou] (mêmes chiffres, pas de mot alarmiste).
 */
class GemmaReformulateur(private val context: Context) : Reformulateur {
    private val verrou = Mutex()
    private var moteur: Engine? = null
    private var indisponible = false

    override suspend fun reformuler(texte: String): String? = withContext(Dispatchers.Default) {
        withTimeoutOrNull(DELAI_MAX_MS) {
            verrou.withLock {
                val engine = moteur() ?: return@withLock null
                runCatching {
                    engine.createConversation(
                        ConversationConfig(
                            systemInstruction = Contents.of(CONSIGNE),
                            samplerConfig = SamplerConfig(40, 0.95, 0.6, 0),
                            maxOutputToken = 160,
                        ),
                    ).use { conversation ->
                        conversation.sendMessage(texte).contents.contents
                            .filterIsInstance<Content.Text>().joinToString("") { it.text }.trim()
                    }
                }.onFailure { Log.w(TAG, "reformulation impossible", it) }.getOrNull()
            }
        }?.takeIf { GardeFou.accepte(texte, it) }
    }

    /** Chargement unique (lent : plusieurs secondes), seulement si le fichier du modèle est présent. */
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
        private const val DELAI_MAX_MS = 12_000L
        private const val TAG = "GemmaReformulateur"
    }
}
