package fr.diabetcare.confident.feature.pdmscan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Photographie un écran de réglage du PDM et renvoie le texte lu sur l'appareil.
 * L'image reste en mémoire le temps de la lecture, elle n'est jamais enregistrée.
 */
@Composable
fun ScanOcrScreen(consigne: String, onTexte: (String) -> Unit, onAnnuler: () -> Unit) {
    val context = LocalContext.current
    var autorise by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { autorise = it }
    LaunchedEffect(Unit) { if (!autorise) demande.launch(Manifest.permission.CAMERA) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(consigne)
        if (autorise) {
            Apercu(Modifier.weight(1f), onTexte)
        } else {
            Text("L'accès à la caméra est refusé. Vous pouvez saisir les valeurs à la main.", Modifier.weight(1f))
        }
        OutlinedButton(onClick = onAnnuler, modifier = Modifier.fillMaxWidth()) { Text("Annuler") }
    }
}

@Composable
private fun Apercu(modifier: Modifier, onTexte: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(LifecycleCameraController.IMAGE_CAPTURE)
            bindToLifecycle(lifecycleOwner)
        }
    }
    val recognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    var enCours by remember { mutableStateOf(false) }
    var erreur by remember { mutableStateOf<String?>(null) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                factory = { PreviewView(it).apply { this.controller = controller } },
                modifier = Modifier.fillMaxSize(),
            )
        }
        erreur?.let { Text(it) }
        Row(Modifier.fillMaxWidth()) {
            Button(
                enabled = !enCours,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    enCours = true
                    erreur = null
                    controller.takePicture(
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                lire(image, recognizer::process, onTexte) { message ->
                                    erreur = message
                                    enCours = false
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                erreur = "Photo impossible, réessayez."
                                enCours = false
                            }
                        },
                    )
                },
            ) { Text(if (enCours) "Lecture…" else "Photographier l'écran") }
        }
    }
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
private fun lire(
    image: ImageProxy,
    process: (InputImage) -> com.google.android.gms.tasks.Task<com.google.mlkit.vision.text.Text>,
    onTexte: (String) -> Unit,
    onErreur: (String) -> Unit,
) {
    val media = image.image
    if (media == null) {
        image.close()
        return onErreur("Image illisible, réessayez.")
    }
    process(InputImage.fromMediaImage(media, image.imageInfo.rotationDegrees))
        .addOnSuccessListener { resultat ->
            if (resultat.text.isBlank()) onErreur("Aucun texte lu. Rapprochez-vous de l'écran.") else onTexte(resultat.text)
        }
        .addOnFailureListener { onErreur("Lecture impossible, réessayez.") }
        .addOnCompleteListener { image.close() }
}
