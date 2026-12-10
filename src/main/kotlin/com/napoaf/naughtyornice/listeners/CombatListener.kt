package com.napoaf.naughtyornice.listeners

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.models.AttackVerdict
import com.napoaf.naughtyornice.utils.resolvePlayerSource
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import org.bukkit.entity.EnderCrystal
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.AreaEffectCloudApplyEvent
import org.bukkit.event.entity.EntityCombustByEntityEvent
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.PotionSplashEvent
import org.bukkit.potion.PotionEffect
import java.util.UUID

/**
 * Translates every Bukkit damage path into (attacker, victim) and asks ProtectionManager.
 * No rules live here. Covered: melee, projectiles, TNT, pets, Fire Aspect, flaming arrows,
 * splash potions, lingering clouds and end crystals (traced to the player who last hit them).
 */
class CombatListener(private val plugin: NaughtyOrNice) : Listener {

    // End crystal -> (player who last hit it, time). Crystals explode right after being hit.
    private val crystalHitters = HashMap<UUID, Pair<UUID, Long>>()

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDamage(event: EntityDamageByEntityEvent) {
        // Thorns reflects damage back at an attacker who already passed the check.
        if (event.cause == EntityDamageEvent.DamageCause.THORNS) return

        val target = event.entity
        val attacker = resolveAttacker(event.damager)

        if (target is EnderCrystal) {
            if (attacker != null) rememberCrystal(target.uniqueId, attacker.uniqueId)
            return
        }
        if (target !is Player || attacker == null || attacker.uniqueId == target.uniqueId) return

        val verdict = plugin.protection.authorize(attacker, target)
        if (!verdict.allowed) {
            event.isCancelled = true
            notifyBlocked(attacker, target, verdict)
        }
    }

    // Fire Aspect and flaming arrows.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onCombust(event: EntityCombustByEntityEvent) {
        val victim = event.entity as? Player ?: return
        val attacker = resolveAttacker(event.combuster) ?: return
        if (attacker.uniqueId == victim.uniqueId) return

        val verdict = plugin.protection.authorize(attacker, victim)
        if (!verdict.allowed) {
            event.isCancelled = true
            notifyBlocked(attacker, victim, verdict)
        }
    }

    // Splash potions with harmful effects.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onSplash(event: PotionSplashEvent) {
        val attacker = event.potion.shooter as? Player ?: return
        if (!isHarmful(event.potion.effects)) return
        for (entity in event.affectedEntities) {
            if (entity !is Player || entity.uniqueId == attacker.uniqueId) continue
            val verdict = plugin.protection.authorize(attacker, entity)
            if (!verdict.allowed) {
                event.setIntensity(entity, 0.0)
                notifyBlocked(attacker, entity, verdict)
            }
        }
    }

    // Lingering potion clouds.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onCloud(event: AreaEffectCloudApplyEvent) {
        val cloud = event.entity
        val attacker = cloud.source as? Player ?: return
        val baseKey = cloud.basePotionType?.key?.key.orEmpty()
        if (!isHarmful(cloud.customEffects) && HARMFUL_POTIONS.none { it in baseKey }) return
        event.affectedEntities.removeIf { entity ->
            entity is Player && entity.uniqueId != attacker.uniqueId &&
                !plugin.protection.authorize(attacker, entity).allowed
        }
    }

    private fun resolveAttacker(damager: Entity): Player? {
        if (damager is EnderCrystal) {
            val (playerId, time) = crystalHitters[damager.uniqueId] ?: return null
            if (System.currentTimeMillis() - time > CRYSTAL_TTL_MS) return null
            return plugin.server.getPlayer(playerId)
        }
        return resolvePlayerSource(damager)
    }

    private fun rememberCrystal(crystal: UUID, player: UUID) {
        val now = System.currentTimeMillis()
        if (crystalHitters.size > 64) crystalHitters.values.removeIf { now - it.second > CRYSTAL_TTL_MS }
        crystalHitters[crystal] = player to now
    }

    private fun isHarmful(effects: Collection<PotionEffect>): Boolean =
        effects.any { it.type.key.key in HARMFUL_EFFECTS }

    private fun notifyBlocked(attacker: Player, victim: Player, verdict: AttackVerdict) {
        val key = when (verdict) {
            AttackVerdict.BLOCKED_NICE -> "attack-blocked-nice"
            AttackVerdict.BLOCKED_GREEN_ATTACKER -> "attack-blocked-green"
            else -> "attack-blocked"
        }
        plugin.messages.actionBar(attacker, key, Placeholder.unparsed("player", victim.name))
    }

    private companion object {
        const val CRYSTAL_TTL_MS = 30_000L
        // Base potion type keys of lingering potions that hurt (harming, poison, weakness, slowness, turtle master).
        val HARMFUL_POTIONS = listOf("harming", "poison", "weakness", "slowness", "turtle_master")
        val HARMFUL_EFFECTS = setOf(
            "instant_damage", "poison", "wither", "weakness", "slowness",
            "blindness", "nausea", "hunger", "mining_fatigue", "levitation", "darkness",
        )
    }
}
