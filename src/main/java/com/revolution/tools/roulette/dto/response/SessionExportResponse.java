package com.revolution.tools.roulette.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Exported session data for backup or later analysis.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionExportResponse {

    /**
     * Export format version for compatibility.
     */
    @Builder.Default
    private String version = "1.0";

    /**
     * When this export was created.
     */
    private LocalDateTime exportedAt;

    /**
     * Session metadata.
     */
    private SessionMetadata session;

    /**
     * All spins in order.
     */
    private List<Integer> spins;

    /**
     * Spin details if requested.
     */
    private List<SpinDetail> spinDetails;

    /**
     * Player tracking data if available.
     */
    private List<PlayerData> players;

    /**
     * Player wins if available.
     */
    private List<PlayerWinData> playerWins;

    /**
     * Backtest-ready format (just the numbers).
     */
    private String backtestFormat;

    /**
     * CSV format.
     */
    private String csvFormat;

    /**
     * Session metadata.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SessionMetadata {
        private Long sessionId;
        private String sessionUuid;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private BigDecimal initialBankroll;
        private BigDecimal finalBankroll;
        private BigDecimal profit;
        private Integer totalSpins;
        private Integer totalWins;
        private Integer totalLosses;
        private String status;
    }

    /**
     * Detailed spin data.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SpinDetail {
        private Integer index;
        private Integer number;
        private String color;
        private String section;
        private Integer dozen;
        private Boolean isEven;
        private Boolean isHigh;
        private LocalDateTime timestamp;
    }

    /**
     * Player tracking data.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlayerData {
        private String playerIdentifier;
        private Integer totalWins;
        private BigDecimal totalAmountWon;
        private Boolean isHighRoller;
        private LocalDateTime firstSeen;
        private LocalDateTime lastSeen;
    }

    /**
     * Individual player win records.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlayerWinData {
        private Integer spinIndex;
        private Integer winningNumber;
        private String playerName;
        private BigDecimal amountWon;
        private LocalDateTime timestamp;
    }
}
