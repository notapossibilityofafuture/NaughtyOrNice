package com.napoaf.naughtyornice.utils

import com.napoaf.naughtyornice.models.LifeColor
import net.kyori.adventure.text.format.NamedTextColor

fun LifeColor.textColor(): NamedTextColor = when (this) {
    LifeColor.GREEN -> NamedTextColor.GREEN
    LifeColor.YELLOW -> NamedTextColor.YELLOW
    LifeColor.RED -> NamedTextColor.RED
    LifeColor.ELIMINATED -> NamedTextColor.GRAY
}
