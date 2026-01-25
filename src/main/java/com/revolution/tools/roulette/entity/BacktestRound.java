package com.revolution.tools.roulette.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Entity representing a single round in a backtest simulation.
 * Stores the bet placed, outcome, and profit/loss for each spin.
 */
@Entity
@Table(name = "backtest_rounds", indexes = {
    @Index(name = "idx_btr_session", columnList = "backtest_session_id"),
    @Index(name = "idx_btr_spin_index", columnList = "spin_index")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BacktestRound {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Parent backtest session.
     */
    @Column(name = "backtest_session_id", nullable = false)
    private Long backtestSessionId;

    /**
     * Index of this spin in the historical data (0-based).
     */
    @Column(name = "spin_index", nullable = false)
    private Integer spinIndex;

    /**
     * The actual winning number for this spin.
     */
    @Column(name = "winning_number", nullable = false)
    private Integer winningNumber;

    /**
     * Numbers that were bet on (comma-separated).
     */
    @Column(name = "bet_numbers", length = 200)
    private String betNumbers;

    /**
     * Number of numbers bet on.
     */
    @Column(name = "numbers_bet_count")
    private Integer numbersBetCount;

    /**
     * Total stake for this round.
     */
    @Column(name = "stake", precision = 10, scale = 2)
    private BigDecimal stake;

    /**
     * Whether the bet won (hit at least one number).
     */
    @Column(name = "is_win")
    private Boolean isWin;

    /**
     * How many of the bet numbers matched the winning number.
     */
    @Column(name = "numbers_hit")
    private Integer numbersHit;

    /**
     * Payout received (0 if lost).
     */
    @Column(name = "payout", precision = 10, scale = 2)
    private BigDecimal payout;

    /**
     * Net profit/loss for this round.
     */
    @Column(name = "profit_loss", precision = 10, scale = 2)
    private BigDecimal profitLoss;

    /**
     * Bankroll after this round.
     */
    @Column(name = "bankroll_after", precision = 12, scale = 2)
    private BigDecimal bankrollAfter;

    /**
     * Crowd sentiment at time of bet (if applicable).
     */
    @Column(name = "crowd_sentiment", length = 30)
    private String crowdSentiment;

    /**
     * Concentration score at time of bet (if applicable).
     */
    @Column(name = "concentration_score", precision = 4, scale = 2)
    private BigDecimal concentrationScore;

    /**
     * Reasoning for bet selection.
     */
    @Column(name = "reasoning", length = 500)
    private String reasoning;

    /**
     * Calculate profit/loss for this round.
     * Straight bet pays 35:1.
     */
    public void calculateResult(BigDecimal stakePerNumber) {
        if (betNumbers == null || betNumbers.isEmpty()) {
            isWin = false;
            numbersHit = 0;
            payout = BigDecimal.ZERO;
            profitLoss = BigDecimal.ZERO;
            return;
        }

        // Check if winning number is in bet numbers
        String[] numbers = betNumbers.split(",");
        numbersBetCount = numbers.length;
        numbersHit = 0;

        for (String numStr : numbers) {
            try {
                int num = Integer.parseInt(numStr.trim());
                if (num == winningNumber) {
                    numbersHit++;
                }
            } catch (NumberFormatException e) {
                // Skip invalid numbers
            }
        }

        isWin = numbersHit > 0;

        // Calculate payout: 35:1 for each winning number
        if (isWin) {
            payout = stakePerNumber.multiply(BigDecimal.valueOf(35 + 1)).multiply(BigDecimal.valueOf(numbersHit));
        } else {
            payout = BigDecimal.ZERO;
        }

        // Profit = payout - total stake
        stake = stakePerNumber.multiply(BigDecimal.valueOf(numbersBetCount));
        profitLoss = payout.subtract(stake);
    }

    /**
     * Parse bet numbers to array.
     */
    public int[] getBetNumbersArray() {
        if (betNumbers == null || betNumbers.isEmpty()) {
            return new int[0];
        }
        String[] parts = betNumbers.split(",");
        int[] result = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                result[i] = Integer.parseInt(parts[i].trim());
            } catch (NumberFormatException e) {
                result[i] = -1;
            }
        }
        return result;
    }
}
