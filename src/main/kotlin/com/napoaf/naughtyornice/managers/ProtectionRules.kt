package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.AttackVerdict
import com.napoaf.naughtyornice.models.LifeColor
import com.napoaf.naughtyornice.models.PlayerData

/**
 * The PvP rulebook as a pure function, with no Bukkit types so it can be unit tested.
 *
 * Order matters:
 *  1. Nice List immunity beats every other rule, with no exception (not even self-defense).
 *  2. Eliminated players (spectators) are ignored.
 *  3. Self-defense: a Naughty List player may hit back anyone who hit them within the window,
 *     whatever the colors are (this is the only way a green can attack).
 *  4. Attacker color decides: green cannot attack, yellow cannot attack green, red can attack anyone.
 *     Naughty List victims have no color protection, so yellow can attack a naughty green.
 */
object ProtectionRules {

    fun evaluate(
        attacker: PlayerData,
        victim: PlayerData,
        /** True when the victim hit the attacker within the self-defense window. */
        victimAttackedRecently: Boolean,
    ): AttackVerdict {
        if (victim.nice) return AttackVerdict.BLOCKED_NICE
        if (attacker.eliminated || victim.eliminated) return AttackVerdict.ALLOWED_SPECTATOR
        if (attacker.naughty && victimAttackedRecently) return AttackVerdict.ALLOWED_SELF_DEFENSE

        return when (attacker.color) {
            LifeColor.GREEN -> AttackVerdict.BLOCKED_GREEN_ATTACKER
            LifeColor.RED -> AttackVerdict.ALLOWED_RED_ATTACKER
            LifeColor.YELLOW -> when {
                victim.color != LifeColor.GREEN -> AttackVerdict.ALLOWED_YELLOW_ATTACKER
                victim.naughty -> AttackVerdict.ALLOWED_NAUGHTY_VICTIM
                else -> AttackVerdict.BLOCKED_YELLOW_VS_GREEN
            }
            LifeColor.ELIMINATED -> AttackVerdict.ALLOWED_SPECTATOR
        }
    }
}
