package com.revolution.tools.roulette.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Request for bulk importing spin data with optional player wins.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkImportRequest {

    /**
     * List of spins to import.
     */
    @NotEmpty(message = "Spins are required")
    private List<SpinImport> spins;

    /**
     * Optional: Create a new session with these spins.
     */
    @Builder.Default
    private Boolean createSession = false;

    /**
     * Initial bankroll if creating a session.
     */
    private BigDecimal initialBankroll;

    /**
     * Optional description.
     */
    private String description;

    /**
     * Single spin import data.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SpinImport {

        /**
         * The winning number (0-36).
         */
        @NotNull(message = "Spin number is required")
        private Integer number;

        /**
         * Optional: Timestamp as ISO string or epoch millis.
         */
        private String timestamp;

        /**
         * Optional: List of winners observed for this spin.
         */
        private List<WinnerImport> winners;
    }

    /**
     * Winner data for a spin.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WinnerImport {

        /**
         * Player identifier.
         */
        private String playerName;

        /**
         * Amount won.
         */
        private BigDecimal amountWon;
    }
}
