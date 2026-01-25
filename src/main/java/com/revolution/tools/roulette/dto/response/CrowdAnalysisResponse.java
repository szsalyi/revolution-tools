package com.revolution.tools.roulette.dto.response;

import com.revolution.tools.roulette.enums.CrowdSentiment;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Response containing crowd betting analysis.
 *
 * Example:
 * {
 *   "sentiment": "CONCENTRATED_NUMBERS",
 *   "crowdHotNumbers": [17, 23, 32, 5],
 *   "crowdColdNumbers": [1, 2, 8, 13, 27, 31],
 *   "crowdHotSections": ["VOISINS", "TIERS"],
 *   "concentrationScore": 0.72,
 *   "confidence": "HIGH",
 *   "playersAnalyzed": 8,
 *   "highRollersActive": 2,
 *   "reasoning": "8 players observed over 15 spins. Numbers 17,23,32 have multiple winner hits.",
 *   "contrarianSuggestion": {
 *     "numbers": [1, 8, 13, 27],
 *     "reasoning": "These numbers have zero winner activity - crowd is ignoring them."
 *   }
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrowdAnalysisResponse {

    /**
     * Overall crowd sentiment assessment.
     */
    private CrowdSentiment sentiment;

    /**
     * Numbers the crowd appears to be betting heavily on (based on winner patterns).
     */
    private List<Integer> crowdHotNumbers;

    /**
     * Numbers the crowd appears to be ignoring (no winner activity).
     */
    private List<Integer> crowdColdNumbers;

    /**
     * Sections with high crowd activity.
     */
    private List<String> crowdHotSections;

    /**
     * Sections with low crowd activity.
     */
    private List<String> crowdColdSections;

    /**
     * Concentration score (0.0-1.0): How clustered are crowd bets?
     * Higher = more concentrated = stronger contrarian signal.
     */
    private BigDecimal concentrationScore;

    /**
     * Analysis confidence: HIGH, MEDIUM, LOW.
     */
    private String confidence;

    /**
     * Number of unique players analyzed.
     */
    private Integer playersAnalyzed;

    /**
     * Number of high rollers active.
     */
    private Integer highRollersActive;

    /**
     * Number of spins included in analysis.
     */
    private Integer spinsAnalyzed;

    /**
     * Total win amount observed in analysis window.
     */
    private BigDecimal totalWinsInWindow;

    /**
     * Human-readable explanation of the analysis.
     */
    private String reasoning;

    /**
     * High roller positions (if any).
     */
    private List<HighRollerPosition> highRollerPositions;

    /**
     * Timestamp of this analysis.
     */
    private LocalDateTime analyzedAt;

    /**
     * Represents a high roller's detected position.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HighRollerPosition {
        private String playerId;
        private List<Integer> recentWinningNumbers;
        private BigDecimal totalWinAmount;
        private String estimatedStrategy;
    }
}
