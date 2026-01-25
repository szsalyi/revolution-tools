package com.revolution.tools.roulette.entity;

import com.revolution.tools.roulette.enums.RouletteColor;
import com.revolution.tools.roulette.enums.RouletteSection;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entity representing a single observed win by a tracked player.
 * Records what number won, when, and the amount (if visible).
 */
@Entity
@Table(name = "player_win_records", indexes = {
    @Index(name = "idx_pwr_player_id", columnList = "player_id"),
    @Index(name = "idx_pwr_session_id", columnList = "session_id"),
    @Index(name = "idx_pwr_spin_id", columnList = "spin_id"),
    @Index(name = "idx_pwr_winning_number", columnList = "winning_number"),
    @Index(name = "idx_pwr_timestamp", columnList = "timestamp")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlayerWinRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Reference to the tracked player who won.
     */
    @Column(name = "player_id", nullable = false)
    private Long playerId;

    /**
     * Session this win occurred in.
     */
    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    /**
     * Reference to the spin when this win occurred (if recorded).
     */
    @Column(name = "spin_id")
    private Long spinId;

    /**
     * The winning number (0-36).
     */
    @Column(name = "winning_number", nullable = false)
    private Integer winningNumber;

    /**
     * Amount won (if visible in UI).
     */
    @Column(name = "amount_won", precision = 10, scale = 2)
    private BigDecimal amountWon;

    /**
     * Color of the winning number.
     */
    @Column(name = "color", length = 10)
    @Enumerated(EnumType.STRING)
    private RouletteColor color;

    /**
     * Section of the winning number.
     */
    @Column(name = "section", length = 20)
    @Enumerated(EnumType.STRING)
    private RouletteSection section;

    /**
     * Dozen (1, 2, or 3).
     */
    @Column(name = "dozen")
    private Integer dozen;

    /**
     * Whether the number is even.
     */
    @Column(name = "is_even")
    private Boolean isEven;

    /**
     * Whether the number is high (19-36).
     */
    @Column(name = "is_high")
    private Boolean isHigh;

    /**
     * Sequence number within the session.
     */
    @Column(name = "sequence_in_session")
    private Integer sequenceInSession;

    /**
     * Timestamp when this win was observed/recorded.
     */
    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @PrePersist
    protected void onCreate() {
        if (timestamp == null) {
            timestamp = LocalDateTime.now();
        }
        calculateDerivedProperties();
    }

    /**
     * Calculates derived properties from the winning number.
     */
    private void calculateDerivedProperties() {
        if (winningNumber == null) return;

        // Calculate color
        if (winningNumber == 0) {
            color = RouletteColor.GREEN;
        } else if (isRedNumber(winningNumber)) {
            color = RouletteColor.RED;
        } else {
            color = RouletteColor.BLACK;
        }

        // Calculate dozen
        if (winningNumber == 0) {
            dozen = null;
        } else if (winningNumber <= 12) {
            dozen = 1;
        } else if (winningNumber <= 24) {
            dozen = 2;
        } else {
            dozen = 3;
        }

        // Calculate even/odd
        isEven = winningNumber != 0 && winningNumber % 2 == 0;

        // Calculate high/low
        if (winningNumber == 0) {
            isHigh = null;
        } else {
            isHigh = winningNumber >= 19;
        }

        // Calculate section
        section = calculateSection(winningNumber);
    }

    private boolean isRedNumber(int number) {
        int[] redNumbers = {1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36};
        for (int red : redNumbers) {
            if (number == red) return true;
        }
        return false;
    }

    private RouletteSection calculateSection(int number) {
        if (number == 0) {
            return RouletteSection.ZERO;
        }

        int[] voisins = {22, 18, 29, 7, 28, 12, 35, 3, 26, 0, 32, 15, 19, 4, 21, 2, 25};
        for (int v : voisins) {
            if (number == v) return RouletteSection.VOISINS;
        }

        int[] orphelins = {1, 20, 14, 31, 9, 17, 34, 6};
        for (int o : orphelins) {
            if (number == o) return RouletteSection.ORPHELINS;
        }

        return RouletteSection.TIERS;
    }
}
