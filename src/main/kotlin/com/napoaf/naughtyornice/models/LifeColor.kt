package com.napoaf.naughtyornice.models

enum class LifeColor {
    GREEN, YELLOW, RED, ELIMINATED;

    companion object {
        const val MAX_LIVES = 3

        fun fromLives(lives: Int): LifeColor = when {
            lives <= 0 -> ELIMINATED
            lives == 1 -> RED
            lives == 2 -> YELLOW
            else -> GREEN
        }
    }
}
