package com.revolution.tools.roulette.enums;

/**
 * Betting strategy types for the player tracking system.
 * Determines how to position bets relative to observed crowd behavior.
 */
public enum BetStrategy {
    /**
     * Bet AGAINST the crowd - on numbers/sections the crowd is ignoring.
     * Theory: If system optimizes against crowd, neglected numbers may hit.
     */
    CONTRARIAN,

    /**
     * Bet WITH the crowd - follow where winners are appearing.
     * Theory: Winners indicate where successful bets are placed.
     */
    FOLLOW_CROWD,

    /**
     * Specifically fade high roller positions.
     * Theory: System may target large bet concentrations.
     */
    FADE_HIGH_ROLLERS,

    /**
     * Follow high roller positions.
     * Theory: High rollers may have inside knowledge or better systems.
     */
    FOLLOW_HIGH_ROLLERS,

    /**
     * Mixed strategy - combine multiple signals.
     */
    HYBRID,

    /**
     * Ignore crowd data - use only pattern analysis.
     */
    PATTERN_ONLY
}
