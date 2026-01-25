package com.revolution.tools.roulette.entity;

import com.revolution.tools.roulette.enums.CrowdSentiment;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entity representing a snapshot of crowd betting analysis at a point in time.
 * Used to track how crowd sentiment evolves during a session.
 */
@Entity
@Table(name = "crowd_snapshots", indexes = {
    @Index(name = "idx_cs_session_id", columnList = "session_id"),
    @Index(name = "idx_cs_timestamp", columnList = "timestamp")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrowdSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    /**
     * Spin sequence number when this snapshot was taken.
     */
    @Column(name = "spin_sequence", nullable = false)
    private Integer spinSequence;

    /**
     * Overall crowd sentiment assessment.
     */
    @Column(name = "sentiment", nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    private CrowdSentiment sentiment;

    /**
     * Numbers the crowd appears to be betting on (comma-separated).
     */
    @Column(name = "estimated_hot_numbers", length = 100)
    private String estimatedHotNumbers;

    /**
     * Numbers the crowd appears to be ignoring (comma-separated).
     */
    @Column(name = "estimated_cold_numbers", length = 100)
    private String estimatedColdNumbers;

    /**
     * Sections with high crowd activity (comma-separated).
     */
    @Column(name = "estimated_hot_sections", length = 100)
    private String estimatedHotSections;

    /**
     * Concentration score (0.0-1.0): How clustered are crowd bets?
     * Higher = more concentrated, better contrarian signal.
     */
    @Column(name = "concentration_score", precision = 3, scale = 2)
    private BigDecimal concentrationScore;

    /**
     * Number of unique players observed in this analysis window.
     */
    @Column(name = "players_observed")
    private Integer playersObserved;

    /**
     * Number of high rollers active in this window.
     */
    @Column(name = "high_rollers_active")
    private Integer highRollersActive;

    /**
     * Total win amount observed in analysis window.
     */
    @Column(name = "total_wins_observed", precision = 12, scale = 2)
    private BigDecimal totalWinsObserved;

    /**
     * Confidence level in this analysis (LOW, MEDIUM, HIGH).
     */
    @Column(name = "confidence", length = 10)
    private String confidence;

    /**
     * Number of spins analyzed for this snapshot.
     */
    @Column(name = "spins_analyzed")
    private Integer spinsAnalyzed;

    /**
     * Recommended contrarian numbers based on this analysis (comma-separated).
     */
    @Column(name = "contrarian_suggestions", length = 100)
    private String contrarianSuggestions;

    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @PrePersist
    protected void onCreate() {
        if (timestamp == null) {
            timestamp = LocalDateTime.now();
        }
        if (playersObserved == null) playersObserved = 0;
        if (highRollersActive == null) highRollersActive = 0;
        if (spinsAnalyzed == null) spinsAnalyzed = 0;
    }

    /**
     * Calculates confidence level based on available data.
     */
    public void calculateConfidence() {
        if (playersObserved >= 5 && spinsAnalyzed >= 10) {
            confidence = "HIGH";
        } else if (playersObserved >= 3 && spinsAnalyzed >= 5) {
            confidence = "MEDIUM";
        } else {
            confidence = "LOW";
        }
    }

    /**
     * Parses hot numbers string to array.
     */
    public int[] getHotNumbersArray() {
        return parseNumberString(estimatedHotNumbers);
    }

    /**
     * Parses cold numbers string to array.
     */
    public int[] getColdNumbersArray() {
        return parseNumberString(estimatedColdNumbers);
    }

    /**
     * Parses contrarian suggestions to array.
     */
    public int[] getContrarianArray() {
        return parseNumberString(contrarianSuggestions);
    }

    private int[] parseNumberString(String numbers) {
        if (numbers == null || numbers.isEmpty()) {
            return new int[0];
        }
        String[] parts = numbers.split(",");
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
