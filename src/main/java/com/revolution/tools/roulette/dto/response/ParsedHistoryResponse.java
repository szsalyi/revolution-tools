package com.revolution.tools.roulette.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Response after parsing spin history from text.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ParsedHistoryResponse {

    /**
     * Whether parsing was successful.
     */
    private Boolean success;

    /**
     * Parsed spin numbers in order.
     */
    private List<Integer> spins;

    /**
     * Total number of spins parsed.
     */
    private Integer spinCount;

    /**
     * Format that was detected/used.
     */
    private String detectedFormat;

    /**
     * Any numbers that couldn't be parsed.
     */
    private List<String> invalidEntries;

    /**
     * Quick statistics about the parsed data.
     */
    private QuickStats stats;

    /**
     * Any warnings during parsing.
     */
    private List<String> warnings;

    /**
     * Error message if parsing failed.
     */
    private String errorMessage;

    /**
     * Ready-to-use JSON for backtest endpoint.
     */
    private String backtestReadyJson;

    /**
     * Quick statistics for parsed data.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuickStats {
        /**
         * Number frequency map (top 10).
         */
        private Map<Integer, Long> topNumbers;

        /**
         * Numbers that never appeared.
         */
        private List<Integer> missingNumbers;

        /**
         * Red/Black/Green distribution.
         */
        private ColorDistribution colorDistribution;

        /**
         * Longest streak of same number.
         */
        private Integer longestRepeat;

        /**
         * Most frequent number.
         */
        private Integer hottestNumber;

        /**
         * Least frequent number (that appeared at least once).
         */
        private Integer coldestNumber;
    }

    /**
     * Color distribution in the data.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ColorDistribution {
        private Integer red;
        private Integer black;
        private Integer green;
        private Double redPercent;
        private Double blackPercent;
        private Double greenPercent;
    }
}
