package com.napoaf.naughtyornice.models

/**
 * Result of a PvP check. [combat] is true when the attack counts as real player combat
 * (used to open the Naughty List self-defense window).
 */
enum class AttackVerdict(val allowed: Boolean, val combat: Boolean) {
    ALLOWED_INACTIVE(true, false),
    ALLOWED_UNTRACKED(true, false),
    ALLOWED_SPECTATOR(true, false),
    ALLOWED_SELF_DEFENSE(true, true),
    ALLOWED_YELLOW_ATTACKER(true, true),
    ALLOWED_RED_ATTACKER(true, true),
    ALLOWED_NAUGHTY_VICTIM(true, true),
    BLOCKED_GREEN_ATTACKER(false, false),
    BLOCKED_YELLOW_VS_GREEN(false, false),
    BLOCKED_NICE(false, false),
}
