package com.revolution.tools.roulette.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request to parse spin history from pasted text.
 * Supports various formats from Evolution Gaming UI.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ParseHistoryRequest {

    /**
     * Raw text copied from Evolution UI or other source.
     * Examples of supported formats:
     * - "17, 32, 4, 21, 0, 15" (comma-separated)
     * - "17 32 4 21 0 15" (space-separated)
     * - "17\n32\n4\n21" (newline-separated)
     * - "17-32-4-21-0-15" (dash-separated)
     * - Mixed: "17, 32 4\n21-0 15"
     */
    @NotBlank(message = "History text is required")
    private String historyText;

    /**
     * Optional: Specify the delimiter if auto-detection fails.
     * Values: "comma", "space", "newline", "dash", "auto" (default)
     */
    @Builder.Default
    private String delimiter = "auto";

    /**
     * Whether to reverse the order (oldest first vs newest first).
     * Default: false (assumes oldest first, which is standard for backtesting)
     */
    @Builder.Default
    private Boolean reverseOrder = false;

    /**
     * Optional description for the imported data.
     */
    private String description;
}
