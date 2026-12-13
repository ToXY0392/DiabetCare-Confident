plugins {
    alias(libs.plugins.android.library)
}

dependencies {
    api(project(":core:model"))
    implementation(libs.androidx.core.ktx)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
