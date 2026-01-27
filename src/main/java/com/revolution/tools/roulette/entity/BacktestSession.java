package com.revolution.tools.roulette.entity;

import com.revolution.tools.roulette.enums.BacktestStrategy;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entity representing a backtesting session.
 * Stores configuration and aggregate results of a strategy backtest.
 */
@Entity
@Table(name = "backtest_sessions", indexes = {
    @Index(name = "idx_bt_strategy", columnList = "strategy"),
    @Index(name = "idx_bt_created", columnList = "created_at")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BacktestSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Strategy being tested.
     */
    @Column(name = "strategy", nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    private BacktestStrategy strategy;

    /**
     * Description of the backtest run.
     */
    @Column(name = "description", length = 500)
    private String description;

    // === Configuration ===

    /**
     * Starting bankroll for simulation.
     */
    @Column(name = "initial_bankroll", nullable = false, precision = 12, scale = 2)
    private BigDecimal initialBankroll;

    /**
     * Stake per bet (flat betting).
     */
    @Column(name = "stake_per_bet", nullable = false, precision = 10, scale = 2)
    private BigDecimal stakePerBet;

    /**
     * Number of numbers to bet on each spin.
     */
    @Column(name = "numbers_per_bet", nullable = false)
    private Integer numbersPerBet;

    /**
     * Lookback window for pattern analysis.
     */
    @Column(name = "lookback_spins")
    private Integer lookbackSpins;

    /**
     * Total spins in the historical data.
     */
    @Column(name = "total_spins", nullable = false)
    private Integer totalSpins;

    /**
     * Spins where bets were actually placed (after warmup).
     */
    @Column(name = "betting_spins", nullable = false)
    private Integer bettingSpins;

    // === Results ===

    /**
     * Final bankroll after simulation.
     */
    @Column(name = "final_bankroll", precision = 12, scale = 2)
    private BigDecimal finalBankroll;

    /**
     * Total profit/loss.
     */
    @Column(name = "total_profit", precision = 12, scale = 2)
    private BigDecimal totalProfit;

    /**
     * Return on investment percentage.
     */
    @Column(name = "roi_percent", precision = 8, scale = 4)
    private BigDecimal roiPercent;

    /**
     * Number of winning bets.
     */
    @Column(name = "wins")
    private Integer wins;

    /**
     * Number of losing bets.
     */
    @Column(name = "losses")
    private Integer losses;

    /**
     * Win rate percentage.
     */
    @Column(name = "win_rate_percent", precision = 6, scale = 2)
    private BigDecimal winRatePercent;

    /**
     * Total amount wagered.
     */
    @Column(name = "total_wagered", precision = 12, scale = 2)
    private BigDecimal totalWagered;

    /**
     * Total amount won (payouts).
     */
    @Column(name = "total_won", precision = 12, scale = 2)
    private BigDecimal totalWon;

    /**
     * Peak bankroll during simulation.
     */
    @Column(name = "peak_bankroll", precision = 12, scale = 2)
    private BigDecimal peakBankroll;

    /**
     * Lowest bankroll during simulation.
     */
    @Column(name = "lowest_bankroll", precision = 12, scale = 2)
    private BigDecimal lowestBankroll;

    /**
     * Maximum drawdown percentage.
     */
    @Column(name = "max_drawdown_percent", precision = 6, scale = 2)
    private BigDecimal maxDrawdownPercent;

    /**
     * Longest winning streak.
     */
    @Column(name = "longest_win_streak")
    private Integer longestWinStreak;

    /**
     * Longest losing streak.
     */
    @Column(name = "longest_lose_streak")
    private Integer longestLoseStreak;

    /**
     * Average numbers hit per winning bet.
     */
    @Column(name = "avg_numbers_hit", precision = 4, scale = 2)
    private BigDecimal avgNumbersHit;

    /**
     * Execution time in milliseconds.
     */
    @Column(name = "execution_time_ms")
    private Long executionTimeMs;

    /**
     * Status: RUNNING, COMPLETED, FAILED.
     */
    @Column(name = "status", length = 20)
    private String status;

    /**
     * Error message if failed.
     */
    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = "RUNNING";
        }
        if (lookbackSpins == null) {
            lookbackSpins = 15;
        }
        if (numbersPerBet == null) {
            numbersPerBet = 6;
        }
    }

    /**
     * Calculate derived metrics after simulation.
     */
    public void calculateMetrics() {
        if (wins != null && losses != null) {
            int total = wins + losses;
            if (total > 0) {
                winRatePercent = BigDecimal.valueOf(wins * 100.0 / total);
            }
        }

        if (initialBankroll != null && finalBankroll != null) {
            totalProfit = finalBankroll.subtract(initialBankroll);
            if (initialBankroll.compareTo(BigDecimal.ZERO) > 0) {
                roiPercent = totalProfit.multiply(BigDecimal.valueOf(100))
                        .divide(initialBankroll, 4, BigDecimal.ROUND_HALF_UP);
            }
        }

        if (peakBankroll != null && lowestBankroll != null && peakBankroll.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal drawdown = peakBankroll.subtract(lowestBankroll);
            maxDrawdownPercent = drawdown.multiply(BigDecimal.valueOf(100))
                    .divide(peakBankroll, 2, BigDecimal.ROUND_HALF_UP);
        }
    }

    /**
     * Mark backtest as completed.
     */
    public void markCompleted() {
        this.status = "COMPLETED";
        this.completedAt = LocalDateTime.now();
        calculateMetrics();
    }

    /**
     * Mark backtest as failed.
     */
    public void markFailed(String error) {
        this.status = "FAILED";
        this.completedAt = LocalDateTime.now();
        this.errorMessage = error;
    }
}
