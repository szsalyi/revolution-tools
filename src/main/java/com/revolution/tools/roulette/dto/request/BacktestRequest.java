package com.revolution.tools.roulette.dto.request;

import com.revolution.tools.roulette.enums.BacktestStrategy;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Request to run a backtest simulation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BacktestRequest {

    /**
     * Strategy to test.
     */
    @NotNull(message = "Strategy is required")
    private BacktestStrategy strategy;

    /**
     * Historical spin numbers to test against.
     * Must be in chronological order (oldest first).
     */
    @NotEmpty(message = "Historical spins are required")
    private List<Integer> historicalSpins;

    /**
     * Starting bankroll for simulation.
     */
    @NotNull(message = "Initial bankroll is required")
    @Min(value = 1, message = "Initial bankroll must be at least 1")
    private BigDecimal initialBankroll;

    /**
     * Stake per number (flat betting).
     * Default: 1.0
     */
    @Builder.Default
    private BigDecimal stakePerNumber = BigDecimal.ONE;

    /**
     * Number of numbers to bet on each spin.
     * Default: 6
     */
    @Builder.Default
    @Min(value = 1, message = "Must bet on at least 1 number")
    private Integer numbersPerBet = 6;

    /**
     * Lookback window for pattern analysis.
     * Default: 15
     */
    @Builder.Default
    @Min(value = 5, message = "Lookback must be at least 5")
    private Integer lookbackSpins = 15;

    /**
     * Optional description for this backtest.
     */
    private String description;

    /**
     * Whether to save individual round details (can be large).
     * Default: true
     */
    @Builder.Default
    private Boolean saveRoundDetails = true;

    /**
     * Simulated player win data for crowd analysis testing.
     * Format: List of (spinIndex, playerCount, totalWinAmount)
     */
    private List<SimulatedCrowdData> simulatedCrowdData;

    /**
     * Simulated crowd data for a spin.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SimulatedCrowdData {
        private Integer spinIndex;
        private Integer playerCount;
        private BigDecimal totalWinAmount;
        private List<Integer> winningPlayerNumbers;
    }
}
