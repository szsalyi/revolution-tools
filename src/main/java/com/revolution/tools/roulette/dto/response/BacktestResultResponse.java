package com.revolution.tools.roulette.dto.response;

import com.revolution.tools.roulette.enums.BacktestStrategy;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Response containing backtest results.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BacktestResultResponse {

    /**
     * Backtest session ID.
     */
    private Long backtestId;

    /**
     * Strategy that was tested.
     */
    private BacktestStrategy strategy;

    /**
     * Description of the backtest.
     */
    private String description;

    /**
     * Status: RUNNING, COMPLETED, FAILED.
     */
    private String status;

    // === Configuration ===

    private BigDecimal initialBankroll;
    private BigDecimal stakePerBet;
    private Integer numbersPerBet;
    private Integer lookbackSpins;
    private Integer totalSpins;
    private Integer bettingSpins;

    // === Results ===

    private BigDecimal finalBankroll;
    private BigDecimal totalProfit;
    private BigDecimal roiPercent;
    private Integer wins;
    private Integer losses;
    private BigDecimal winRatePercent;
    private BigDecimal totalWagered;
    private BigDecimal totalWon;

    // === Risk Metrics ===

    private BigDecimal peakBankroll;
    private BigDecimal lowestBankroll;
    private BigDecimal maxDrawdownPercent;
    private Integer longestWinStreak;
    private Integer longestLoseStreak;
    private BigDecimal avgNumbersHit;

    // === Performance Analysis ===

    /**
     * Whether the strategy was profitable.
     */
    private Boolean profitable;

    /**
     * Performance rating: EXCELLENT, GOOD, NEUTRAL, POOR, TERRIBLE.
     */
    private String performanceRating;

    /**
     * Analysis summary.
     */
    private String analysisSummary;

    /**
     * Bankroll progression points for charting.
     */
    private List<BankrollPoint> bankrollProgression;

    /**
     * Execution time in milliseconds.
     */
    private Long executionTimeMs;

    /**
     * When the backtest was created.
     */
    private LocalDateTime createdAt;

    /**
     * When the backtest completed.
     */
    private LocalDateTime completedAt;

    /**
     * Error message if failed.
     */
    private String errorMessage;

    /**
     * Single point in bankroll progression.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BankrollPoint {
        private Integer spinIndex;
        private BigDecimal bankroll;
    }

    /**
     * Calculate performance rating based on ROI.
     */
    public void calculatePerformanceRating() {
        if (roiPercent == null) {
            performanceRating = "UNKNOWN";
            return;
        }

        double roi = roiPercent.doubleValue();
        if (roi >= 10) {
            performanceRating = "EXCELLENT";
        } else if (roi >= 0) {
            performanceRating = "GOOD";
        } else if (roi >= -10) {
            performanceRating = "NEUTRAL";
        } else if (roi >= -30) {
            performanceRating = "POOR";
        } else {
            performanceRating = "TERRIBLE";
        }

        profitable = roi > 0;
    }
}
