package fr.diabetcare.confident.ui

import android.content.Context

/** Choix Clair/Sombre du tiroir. Absent = suit le téléphone. Pas une donnée de santé : préférences simples. */
object Apparence {
    private const val PREFS = "apparence"
    private const val CLE = "sombre"

    fun lire(context: Context): Boolean? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return if (p.contains(CLE)) p.getBoolean(CLE, false) else null
    }

    fun ecrire(context: Context, sombre: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(CLE, sombre).apply()
}
