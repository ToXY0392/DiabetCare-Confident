plugins {
    alias(libs.plugins.android.library)
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":feature:meal"))
    implementation(project(":feature:dose"))
    implementation(project(":feature:context"))
    testImplementation(libs.junit)
}
