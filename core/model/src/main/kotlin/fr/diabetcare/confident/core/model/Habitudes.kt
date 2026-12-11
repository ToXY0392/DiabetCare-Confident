package fr.diabetcare.confident.core.model

/** Ce que l'historique des repas apprend : dernier poids par aliment (code Ciqual) et aliment le plus fréquent. */
data class Habitudes(
    val derniersPoids: Map<Int, Double> = emptyMap(),
    val habituel: Int? = null,
)
