package com.revolution.tools.roulette.dto.response;

import com.revolution.tools.roulette.enums.BacktestStrategy;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Response comparing multiple strategies' backtest performance.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StrategyComparisonResponse {

    /**
     * List of strategy summaries ranked by performance.
     */
    private List<StrategySummary> strategies;

    /**
     * The best performing strategy.
     */
    private BacktestStrategy bestStrategy;

    /**
     * The worst performing strategy.
     */
    private BacktestStrategy worstStrategy;

    /**
     * Overall analysis text.
     */
    private String analysis;

    /**
     * Whether contrarian outperformed random.
     */
    private Boolean contrarianBeatsRandom;

    /**
     * Contrarian vs Random ROI difference.
     */
    private BigDecimal contrarianVsRandomDiff;

    /**
     * Summary for a single strategy.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StrategySummary {
        private BacktestStrategy strategy;
        private Integer backtestCount;
        private BigDecimal avgRoiPercent;
        private BigDecimal avgWinRatePercent;
        private BigDecimal bestRoiPercent;
        private BigDecimal worstRoiPercent;
        private Integer totalWins;
        private Integer totalLosses;
        private String performanceRating;
        private Integer rank;
    }

    /**
     * Build analysis text.
     */
    public void buildAnalysis() {
        if (strategies == null || strategies.isEmpty()) {
            analysis = "No backtest data available for comparison.";
            return;
        }

        StringBuilder sb = new StringBuilder();

        // Find contrarian and random for comparison
        StrategySummary contrarian = null;
        StrategySummary random = null;

        for (StrategySummary s : strategies) {
            if (s.getStrategy() == BacktestStrategy.CONTRARIAN) {
                contrarian = s;
            } else if (s.getStrategy() == BacktestStrategy.RANDOM) {
                random = s;
            }
        }

        sb.append(String.format("Analyzed %d strategies. ", strategies.size()));

        if (bestStrategy != null) {
            sb.append(String.format("Best: %s. ", bestStrategy));
        }
        if (worstStrategy != null) {
            sb.append(String.format("Worst: %s. ", worstStrategy));
        }

        // Compare contrarian to random (the key test)
        if (contrarian != null && random != null) {
            BigDecimal contrarianRoi = contrarian.getAvgRoiPercent();
            BigDecimal randomRoi = random.getAvgRoiPercent();

            if (contrarianRoi != null && randomRoi != null) {
                contrarianVsRandomDiff = contrarianRoi.subtract(randomRoi);
                contrarianBeatsRandom = contrarianRoi.compareTo(randomRoi) > 0;

                if (contrarianBeatsRandom) {
                    sb.append(String.format("CONTRARIAN outperforms RANDOM by %.2f%% ROI. ",
                            contrarianVsRandomDiff.doubleValue()));
                    sb.append("This suggests the contrarian theory may have merit.");
                } else {
                    sb.append(String.format("RANDOM outperforms CONTRARIAN by %.2f%% ROI. ",
                            contrarianVsRandomDiff.abs().doubleValue()));
                    sb.append("The contrarian theory does not show advantage in this test.");
                }
            }
        }

        analysis = sb.toString();
    }
}
