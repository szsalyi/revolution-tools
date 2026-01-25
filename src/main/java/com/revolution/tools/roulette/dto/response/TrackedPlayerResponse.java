package com.revolution.tools.roulette.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Response containing tracked player information.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrackedPlayerResponse {

    /**
     * Internal player ID.
     */
    private Long id;

    /**
     * Player identifier as shown in UI.
     */
    private String playerIdentifier;

    /**
     * Total wins observed for this player.
     */
    private Integer totalWinsObserved;

    /**
     * Total amount won by this player.
     */
    private BigDecimal totalAmountWon;

    /**
     * Average win amount.
     */
    private BigDecimal averageWinAmount;

    /**
     * Largest single win.
     */
    private BigDecimal largestWin;

    /**
     * Whether this player is classified as a high roller.
     */
    private Boolean isHighRoller;

    /**
     * High roller confidence score (0.0 - 1.0).
     */
    private BigDecimal highRollerConfidence;

    /**
     * Player's favorite numbers (most won on).
     */
    private List<Integer> favoriteNumbers;

    /**
     * Player's favorite sections.
     */
    private List<String> favoriteSections;

    /**
     * First time this player was seen.
     */
    private LocalDateTime firstSeenAt;

    /**
     * Most recent time this player was seen.
     */
    private LocalDateTime lastSeenAt;
}
