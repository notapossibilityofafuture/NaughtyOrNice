package com.napoaf.naughtyornice.utils

import org.bukkit.Bukkit
import org.bukkit.entity.AreaEffectCloud
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.entity.Tameable
import org.bukkit.entity.TNTPrimed

/** Finds the player responsible for a damage source (direct hit, arrow, TNT, pet, potion cloud). */
fun resolvePlayerSource(entity: Entity): Player? = when (entity) {
    is Player -> entity
    is Projectile -> entity.shooter as? Player
    is TNTPrimed -> entity.source as? Player
    is AreaEffectCloud -> entity.source as? Player
    is Tameable -> entity.owner?.uniqueId?.let { Bukkit.getPlayer(it) }
    else -> null
}
