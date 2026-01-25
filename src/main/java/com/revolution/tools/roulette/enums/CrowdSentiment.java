package com.revolution.tools.roulette.enums;

/**
 * Represents the estimated betting sentiment of the crowd based on observed winner patterns.
 * Used to determine contrarian betting strategies.
 */
public enum CrowdSentiment {
    /**
     * Crowd is heavily concentrated on specific numbers.
     * High confidence in crowd position - strong contrarian opportunity.
     */
    CONCENTRATED_NUMBERS,

    /**
     * Crowd is betting heavily on specific wheel sections.
     * Example: Multiple winners on Voisins du Zero numbers.
     */
    CONCENTRATED_SECTIONS,

    /**
     * Crowd is following hot numbers (recent winners).
     * Common pattern when numbers repeat.
     */
    CHASING_HOT,

    /**
     * Crowd is betting on cold/missing numbers.
     * Contrarian to recent results.
     */
    CHASING_COLD,

    /**
     * Crowd bets are spread across the table.
     * Low confidence in crowd position - weak contrarian signal.
     */
    SCATTERED,

    /**
     * High roller activity detected - large wins concentrated.
     * May indicate where big money is positioned.
     */
    HIGH_ROLLER_DOMINATED,

    /**
     * Not enough data to determine crowd sentiment.
     * Need more winner observations.
     */
    UNKNOWN
}
