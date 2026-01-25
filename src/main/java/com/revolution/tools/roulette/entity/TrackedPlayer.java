package com.revolution.tools.roulette.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entity representing a tracked player observed in the Evolution UI.
 * Players are identified by their visible username/avatar shown when they win.
 */
@Entity
@Table(name = "tracked_players", indexes = {
    @Index(name = "idx_tp_session_id", columnList = "session_id"),
    @Index(name = "idx_tp_player_identifier", columnList = "player_identifier"),
    @Index(name = "idx_tp_last_seen", columnList = "last_seen_at")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrackedPlayer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    /**
     * Player identifier as shown in Evolution UI (username, avatar name, or partial ID).
     */
    @Column(name = "player_identifier", nullable = false, length = 100)
    private String playerIdentifier;

    /**
     * First time this player was observed winning.
     */
    @Column(name = "first_seen_at", nullable = false)
    private LocalDateTime firstSeenAt;

    /**
     * Most recent time this player was observed winning.
     */
    @Column(name = "last_seen_at", nullable = false)
    private LocalDateTime lastSeenAt;

    /**
     * Total number of wins observed for this player.
     */
    @Column(name = "total_wins_observed", nullable = false)
    private Integer totalWinsObserved;

    /**
     * Total amount won by this player (sum of all observed wins).
     */
    @Column(name = "total_amount_won", precision = 12, scale = 2)
    private BigDecimal totalAmountWon;

    /**
     * Average win amount for this player.
     */
    @Column(name = "average_win_amount", precision = 10, scale = 2)
    private BigDecimal averageWinAmount;

    /**
     * Largest single win observed.
     */
    @Column(name = "largest_win", precision = 10, scale = 2)
    private BigDecimal largestWin;

    /**
     * Flag indicating if this player is a high roller (large consistent wins).
     */
    @Column(name = "is_high_roller", nullable = false)
    private Boolean isHighRoller;

    /**
     * Confidence score for high roller classification (0.0 - 1.0).
     */
    @Column(name = "high_roller_confidence", precision = 3, scale = 2)
    private BigDecimal highRollerConfidence;

    /**
     * Most frequently won numbers (comma-separated, up to 5).
     */
    @Column(name = "favorite_numbers", length = 50)
    private String favoriteNumbers;

    /**
     * Most frequently won sections (comma-separated).
     */
    @Column(name = "favorite_sections", length = 100)
    private String favoriteSections;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (totalWinsObserved == null) totalWinsObserved = 0;
        if (totalAmountWon == null) totalAmountWon = BigDecimal.ZERO;
        if (isHighRoller == null) isHighRoller = false;
        if (firstSeenAt == null) firstSeenAt = LocalDateTime.now();
        if (lastSeenAt == null) lastSeenAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /**
     * Records a new win for this player and updates statistics.
     */
    public void recordWin(Integer winningNumber, BigDecimal amount) {
        totalWinsObserved++;
        lastSeenAt = LocalDateTime.now();

        if (amount != null) {
            totalAmountWon = totalAmountWon.add(amount);
            averageWinAmount = totalAmountWon.divide(
                BigDecimal.valueOf(totalWinsObserved), 2, BigDecimal.ROUND_HALF_UP);

            if (largestWin == null || amount.compareTo(largestWin) > 0) {
                largestWin = amount;
            }
        }

        updateFavoriteNumbers(winningNumber);
    }

    /**
     * Updates the favorite numbers tracking.
     */
    private void updateFavoriteNumbers(Integer number) {
        if (number == null) return;

        if (favoriteNumbers == null || favoriteNumbers.isEmpty()) {
            favoriteNumbers = String.valueOf(number);
        } else {
            // Keep last 5 winning numbers for pattern tracking
            String[] existing = favoriteNumbers.split(",");
            StringBuilder sb = new StringBuilder();
            int start = Math.max(0, existing.length - 4);
            for (int i = start; i < existing.length; i++) {
                sb.append(existing[i]).append(",");
            }
            sb.append(number);
            favoriteNumbers = sb.toString();
        }
    }

    /**
     * Evaluates if this player should be classified as a high roller.
     * @param sessionMedianWin The median win amount across all players in session
     */
    public void evaluateHighRollerStatus(BigDecimal sessionMedianWin) {
        if (averageWinAmount == null || sessionMedianWin == null ||
            sessionMedianWin.compareTo(BigDecimal.ZERO) == 0) {
            isHighRoller = false;
            highRollerConfidence = BigDecimal.ZERO;
            return;
        }

        // High roller if average win is 3x+ median OR 5+ wins observed
        BigDecimal ratio = averageWinAmount.divide(sessionMedianWin, 2, BigDecimal.ROUND_HALF_UP);
        boolean byAmount = ratio.compareTo(BigDecimal.valueOf(3)) >= 0;
        boolean byFrequency = totalWinsObserved >= 5;

        isHighRoller = byAmount || byFrequency;

        // Calculate confidence based on both factors
        double confidence = 0.0;
        if (byAmount) confidence += 0.5 * Math.min(ratio.doubleValue() / 5.0, 1.0);
        if (byFrequency) confidence += 0.5 * Math.min(totalWinsObserved / 10.0, 1.0);

        highRollerConfidence = BigDecimal.valueOf(Math.min(confidence, 1.0));
    }
}
