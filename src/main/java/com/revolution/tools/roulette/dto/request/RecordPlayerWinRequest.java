package com.revolution.tools.roulette.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request to record a player win observed in the Evolution UI.
 *
 * Example:
 * {
 *   "playerName": "John_88",
 *   "winningNumber": 17,
 *   "amountWon": 350.00
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordPlayerWinRequest {

    /**
     * Player identifier as shown in the Evolution UI.
     * This could be a username, avatar name, or partial identifier.
     */
    @NotBlank(message = "Player name/identifier is required")
    private String playerName;

    /**
     * The winning number (0-36).
     */
    @NotNull(message = "Winning number is required")
    @Min(value = 0, message = "Winning number must be between 0 and 36")
    @Max(value = 36, message = "Winning number must be between 0 and 36")
    private Integer winningNumber;

    /**
     * Amount won (optional - may not always be visible).
     */
    @PositiveOrZero(message = "Amount won must be zero or positive")
    private BigDecimal amountWon;

    /**
     * Optional reference to the spin ID if already recorded.
     */
    private Long spinId;
}
