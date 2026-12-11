plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kover)
}

dependencies {
    implementation(project(":core:model"))
    testImplementation(libs.junit)
}

// Critère phase 4 : calcul de dose couvert à 100 % (lignes et branches), sinon le build échoue.
kover {
    reports {
        verify {
            rule {
                minBound(100, kotlinx.kover.gradle.plugin.dsl.CoverageUnit.LINE)
                minBound(100, kotlinx.kover.gradle.plugin.dsl.CoverageUnit.BRANCH)
            }
        }
    }
}
