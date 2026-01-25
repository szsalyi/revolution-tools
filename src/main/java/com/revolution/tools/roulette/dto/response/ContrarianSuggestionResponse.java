package com.revolution.tools.roulette.dto.response;

import com.revolution.tools.roulette.dto.BetItem;
import com.revolution.tools.roulette.enums.BetStrategy;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Response containing contrarian bet suggestions based on crowd analysis.
 *
 * Example:
 * {
 *   "strategy": "CONTRARIAN",
 *   "primaryNumbers": [1, 8, 13, 27, 31],
 *   "fadeNumbers": [17, 23, 32],
 *   "betItems": [...],
 *   "totalStake": 12.50,
 *   "confidence": "HIGH",
 *   "reasoning": "Crowd concentrated on 17,23,32. Betting on neglected numbers 1,8,13,27,31."
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContrarianSuggestionResponse {

    /**
     * The strategy being applied.
     */
    private BetStrategy strategy;

    /**
     * Primary numbers to bet on (anti-crowd positions).
     */
    private List<Integer> primaryNumbers;

    /**
     * Numbers to avoid/fade (crowd positions).
     */
    private List<Integer> fadeNumbers;

    /**
     * Ready-to-use bet items with stakes.
     */
    private List<BetItem> betItems;

    /**
     * Total stake for all bet items.
     */
    private BigDecimal totalStake;

    /**
     * Recommended stake based on bankroll.
     */
    private BigDecimal recommendedStake;

    /**
     * Confidence level: HIGH, MEDIUM, LOW.
     */
    private String confidence;

    /**
     * Explanation of the contrarian logic.
     */
    private String reasoning;

    /**
     * Sections recommended for betting.
     */
    private List<String> recommendedSections;

    /**
     * Sections to avoid.
     */
    private List<String> avoidSections;

    /**
     * High roller fade recommendations (if any).
     */
    private HighRollerFade highRollerFade;

    /**
     * Any warnings about the suggestion.
     */
    private List<String> warnings;

    /**
     * High roller specific fade information.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HighRollerFade {
        private Integer highRollersDetected;
        private List<Integer> highRollerHotNumbers;
        private String fadeReasoning;
    }
}
