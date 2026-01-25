package com.revolution.tools.roulette.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request to record multiple player wins at once (from a single spin).
 * Useful when multiple players win on the same number.
 *
 * Example:
 * {
 *   "winningNumber": 17,
 *   "winners": [
 *     {"playerName": "John_88", "amountWon": 350.00},
 *     {"playerName": "Sarah_K", "amountWon": 175.00}
 *   ]
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchRecordPlayerWinsRequest {

    /**
     * The winning number for all winners.
     */
    private Integer winningNumber;

    /**
     * List of winners to record.
     */
    @NotEmpty(message = "At least one winner must be provided")
    @Valid
    private List<WinnerEntry> winners;

    /**
     * Optional reference to the spin ID.
     */
    private Long spinId;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WinnerEntry {
        private String playerName;
        private java.math.BigDecimal amountWon;
    }
}
