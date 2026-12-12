plugins {
    alias(libs.plugins.android.library)
}

dependencies {
    // Inférence locale (Gemma 4 E2B) : le modèle est un fichier sur le téléphone, rien n'est envoyé.
    implementation(libs.litertlm.android)
    testImplementation(libs.junit)
}
