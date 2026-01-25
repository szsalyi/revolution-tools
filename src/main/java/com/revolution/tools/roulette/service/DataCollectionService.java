package com.revolution.tools.roulette.service;

import com.revolution.tools.roulette.dto.request.BulkImportRequest;
import com.revolution.tools.roulette.dto.request.ParseHistoryRequest;
import com.revolution.tools.roulette.dto.response.ParsedHistoryResponse;
import com.revolution.tools.roulette.dto.response.SessionExportResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Service for collecting, parsing, importing, and exporting spin data.
 */
public interface DataCollectionService {

    /**
     * Parse spin history from pasted text.
     * Supports various formats from Evolution Gaming UI.
     *
     * @param request Parse request with text
     * @return Parsed spins with statistics
     */
    ParsedHistoryResponse parseHistoryText(ParseHistoryRequest request);

    /**
     * Parse just the numbers from raw text (simple version).
     *
     * @param rawText Raw text with numbers
     * @return List of parsed spin numbers
     */
    List<Integer> parseNumbers(String rawText);

    /**
     * Import spins from CSV file.
     * Expected format: one number per line, or comma-separated.
     *
     * @param file CSV file
     * @return Parsed history response
     */
    ParsedHistoryResponse importFromCsv(MultipartFile file);

    /**
     * Import spins from JSON file.
     * Expected format: {"spins": [17, 32, 4, ...]} or just [17, 32, 4, ...]
     *
     * @param file JSON file
     * @return Parsed history response
     */
    ParsedHistoryResponse importFromJson(MultipartFile file);

    /**
     * Bulk import spins with optional player data.
     *
     * @param request Import request
     * @return Session ID if created, or import statistics
     */
    BulkImportResponse bulkImport(BulkImportRequest request);

    /**
     * Export session data for backup or analysis.
     *
     * @param sessionId Session ID
     * @param includeDetails Whether to include detailed spin data
     * @param includePlayers Whether to include player tracking data
     * @return Export response with all data
     */
    SessionExportResponse exportSession(Long sessionId, boolean includeDetails, boolean includePlayers);

    /**
     * Export session spins as simple list for backtesting.
     *
     * @param sessionId Session ID
     * @return List of spin numbers
     */
    List<Integer> exportSpinsForBacktest(Long sessionId);

    /**
     * Export session as CSV format.
     *
     * @param sessionId Session ID
     * @return CSV string
     */
    String exportSessionAsCsv(Long sessionId);

    /**
     * Validate spin numbers.
     *
     * @param spins List of spin numbers
     * @return List of invalid entries
     */
    List<String> validateSpins(List<Integer> spins);

    /**
     * Result of bulk import operation.
     */
    record BulkImportResponse(
            boolean success,
            int spinsImported,
            int playersImported,
            int winsImported,
            Long sessionId,
            List<String> warnings,
            String errorMessage
    ) {}
}
