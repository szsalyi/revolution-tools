package com.revolution.tools.roulette.enums;

/**
 * Strategies that can be backtested against historical data.
 */
public enum BacktestStrategy {
    /**
     * Bet on numbers that appeared frequently (hot numbers).
     */
    HOT_NUMBERS,

    /**
     * Bet on numbers that haven't appeared (cold/missing numbers).
     */
    COLD_NUMBERS,

    /**
     * Bet against simulated crowd positions.
     */
    CONTRARIAN,

    /**
     * Bet with simulated crowd positions.
     */
    FOLLOW_CROWD,

    /**
     * Fade simulated high roller positions.
     */
    FADE_HIGH_ROLLERS,

    /**
     * Follow simulated high roller positions.
     */
    FOLLOW_HIGH_ROLLERS,

    /**
     * Random number selection (control group).
     */
    RANDOM,

    /**
     * Bet on wheel neighbors of recent winners.
     */
    NEIGHBOR_BETTING,

    /**
     * Bet on specific wheel sections.
     */
    SECTION_BETTING,

    /**
     * Combined strategy using multiple signals.
     */
    COMBINED
}
