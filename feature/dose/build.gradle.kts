plugins {
    alias(libs.plugins.android.library)
}

dependencies {
    implementation(project(":core:model"))
    testImplementation(libs.junit)
}
