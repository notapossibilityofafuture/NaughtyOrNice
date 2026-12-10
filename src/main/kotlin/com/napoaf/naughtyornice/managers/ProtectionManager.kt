package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.NaughtyOrNice
import com.napoaf.naughtyornice.models.AttackVerdict
import org.bukkit.entity.Player
import java.util.UUID

/**
 * Single entry point for PvP checks. Every listener asks [authorize]; the rules themselves live in
 * [ProtectionRules]. This class only adds server context: event running, world list, tracked players
 * and the self-defense timer.
 */
class ProtectionManager(private val plugin: NaughtyOrNice) {

    // (aggressor, target) -> time of the last allowed hit
    private val aggressions = HashMap<Pair<UUID, UUID>, Long>()

    /** Evaluates the attack without side effects. */
    fun evaluate(attacker: Player, victim: Player): AttackVerdict {
        val settings = plugin.settings
        if (!plugin.eventService.active || !settings.protection.enabled) return AttackVerdict.ALLOWED_INACTIVE
        if (!settings.isEventWorld(attacker.world.name)) return AttackVerdict.ALLOWED_INACTIVE

        val a = plugin.lives.get(attacker.uniqueId) ?: return AttackVerdict.ALLOWED_UNTRACKED
        val v = plugin.lives.get(victim.uniqueId) ?: return AttackVerdict.ALLOWED_UNTRACKED

        return ProtectionRules.evaluate(
            attacker = a,
            victim = v,
            victimAttackedRecently = wasAttackedRecently(aggressor = victim.uniqueId, target = attacker.uniqueId),
        )
    }

    /** Evaluates the attack and, if it is real combat, opens the self-defense window for the victim. */
    fun authorize(attacker: Player, victim: Player): AttackVerdict {
        val verdict = evaluate(attacker, victim)
        if (verdict.combat) recordAggression(attacker.uniqueId, victim.uniqueId)
        return verdict
    }

    fun forget(uuid: UUID) {
        aggressions.keys.removeIf { it.first == uuid || it.second == uuid }
    }

    private fun recordAggression(attacker: UUID, victim: UUID) {
        val now = System.currentTimeMillis()
        if (aggressions.size > 200) {
            val window = plugin.settings.protection.selfDefenseWindowMs
            aggressions.values.removeIf { now - it > window }
        }
        aggressions[attacker to victim] = now
    }

    private fun wasAttackedRecently(aggressor: UUID, target: UUID): Boolean {
        val last = aggressions[aggressor to target] ?: return false
        return System.currentTimeMillis() - last <= plugin.settings.protection.selfDefenseWindowMs
    }
}
