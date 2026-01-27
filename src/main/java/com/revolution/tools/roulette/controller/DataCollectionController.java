package com.revolution.tools.roulette.controller;

import com.revolution.tools.roulette.dto.request.BacktestRequest;
import com.revolution.tools.roulette.dto.request.BulkImportRequest;
import com.revolution.tools.roulette.dto.request.ParseHistoryRequest;
import com.revolution.tools.roulette.dto.response.BacktestResultResponse;
import com.revolution.tools.roulette.dto.response.ParsedHistoryResponse;
import com.revolution.tools.roulette.dto.response.SessionExportResponse;
import com.revolution.tools.roulette.dto.response.StrategyComparisonResponse;
import com.revolution.tools.roulette.enums.BacktestStrategy;
import com.revolution.tools.roulette.service.BacktestService;
import com.revolution.tools.roulette.service.DataCollectionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

/**
 * REST controller for data collection, import, and export operations.
 *
 * Makes it easy to:
 * 1. Paste spin history from Evolution UI
 * 2. Import data from CSV/JSON files
 * 3. Export sessions for backup or analysis
 * 4. Quickly run backtests on pasted data
 */
@Slf4j
@RestController
@RequestMapping("/api/roulette/data")
@RequiredArgsConstructor
public class DataCollectionController {

    private final DataCollectionService dataCollectionService;
    private final BacktestService backtestService;

    // ==================== Text Parsing ====================

    /**
     * Parse spin history from pasted text.
     * Supports various formats: comma, space, newline, dash separated.
     *
     * POST /api/roulette/data/parse
     * {
     *   "historyText": "17, 32, 4, 21, 0, 15, 19, 4, 2",
     *   "delimiter": "auto",
     *   "reverseOrder": false
     * }
     *
     * Also accepts raw text in body with Content-Type: text/plain
     */
    @PostMapping("/parse")
    public ResponseEntity<ParsedHistoryResponse> parseHistoryText(
            @Valid @RequestBody ParseHistoryRequest request) {
        log.info("Parsing history text, length: {}", request.getHistoryText().length());

        ParsedHistoryResponse response = dataCollectionService.parseHistoryText(request);

        HttpStatus status = response.getSuccess() ? HttpStatus.OK : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(response);
    }

    /**
     * Quick paste endpoint - just paste the numbers directly.
     * Perfect for copying from Evolution UI history panel.
     *
     * POST /api/roulette/data/paste
     * Content-Type: text/plain
     *
     * 17 32 4 21 0 15 19 4 2
     */
    @PostMapping(value = "/paste", consumes = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<ParsedHistoryResponse> quickPaste(@RequestBody String rawText) {
        log.info("Quick paste, length: {}", rawText.length());

        ParseHistoryRequest request = ParseHistoryRequest.builder()
                .historyText(rawText)
                .delimiter("auto")
                .description("Quick paste import")
                .build();

        ParsedHistoryResponse response = dataCollectionService.parseHistoryText(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Parse and immediately run backtest.
     * Combines paste + backtest in one call.
     *
     * POST /api/roulette/data/parse-and-test?strategy=CONTRARIAN
     * Content-Type: text/plain
     *
     * 17 32 4 21 0 15 19 4 2 ...
     */
    @PostMapping(value = "/parse-and-test", consumes = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<BacktestResultResponse> parseAndTest(
            @RequestBody String rawText,
            @RequestParam(defaultValue = "CONTRARIAN") BacktestStrategy strategy,
            @RequestParam(defaultValue = "1000") BigDecimal bankroll,
            @RequestParam(defaultValue = "6") Integer numbersPerBet) {
        log.info("Parse and test: strategy={}, text length={}", strategy, rawText.length());

        // Parse the text
        List<Integer> spins = dataCollectionService.parseNumbers(rawText);

        if (spins.size() < 20) {
            return ResponseEntity.badRequest().body(
                    BacktestResultResponse.builder()
                            .status("FAILED")
                            .errorMessage("Need at least 20 spins for backtest, found: " + spins.size())
                            .build()
            );
        }

        // Run backtest
        BacktestRequest request = BacktestRequest.builder()
                .strategy(strategy)
                .historicalSpins(spins)
                .initialBankroll(bankroll)
                .stakePerNumber(BigDecimal.ONE)
                .numbersPerBet(numbersPerBet)
                .description("Quick parse and test")
                .build();

        BacktestResultResponse result = backtestService.runBacktest(request);
        return ResponseEntity.ok(result);
    }

    /**
     * Parse and compare all strategies.
     * The key test for your theory!
     *
     * POST /api/roulette/data/parse-and-compare
     * Content-Type: text/plain
     *
     * 17 32 4 21 0 15 19 4 2 ...
     */
    @PostMapping(value = "/parse-and-compare", consumes = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<StrategyComparisonResponse> parseAndCompare(
            @RequestBody String rawText,
            @RequestParam(defaultValue = "1000") BigDecimal bankroll,
            @RequestParam(defaultValue = "6") Integer numbersPerBet) {
        log.info("Parse and compare all strategies, text length={}", rawText.length());

        // Parse the text
        List<Integer> spins = dataCollectionService.parseNumbers(rawText);

        if (spins.size() < 20) {
            return ResponseEntity.badRequest().body(
                    StrategyComparisonResponse.builder()
                            .analysis("Need at least 20 spins for comparison, found: " + spins.size())
                            .build()
            );
        }

        // Run all strategies
        BacktestRequest baseRequest = BacktestRequest.builder()
                .historicalSpins(spins)
                .initialBankroll(bankroll)
                .stakePerNumber(BigDecimal.ONE)
                .numbersPerBet(numbersPerBet)
                .build();

        StrategyComparisonResponse result = backtestService.runAllStrategies(spins, baseRequest);
        return ResponseEntity.ok(result);
    }

    // ==================== File Import ====================

    /**
     * Import spins from CSV file.
     *
     * POST /api/roulette/data/import/csv
     * Content-Type: multipart/form-data
     */
    @PostMapping("/import/csv")
    public ResponseEntity<ParsedHistoryResponse> importFromCsv(
            @RequestParam("file") MultipartFile file) {
        log.info("Importing CSV: {}", file.getOriginalFilename());

        ParsedHistoryResponse response = dataCollectionService.importFromCsv(file);

        HttpStatus status = response.getSuccess() ? HttpStatus.OK : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(response);
    }

    /**
     * Import spins from JSON file.
     *
     * POST /api/roulette/data/import/json
     * Content-Type: multipart/form-data
     */
    @PostMapping("/import/json")
    public ResponseEntity<ParsedHistoryResponse> importFromJson(
            @RequestParam("file") MultipartFile file) {
        log.info("Importing JSON: {}", file.getOriginalFilename());

        ParsedHistoryResponse response = dataCollectionService.importFromJson(file);

        HttpStatus status = response.getSuccess() ? HttpStatus.OK : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(response);
    }

    /**
     * Bulk import with optional session creation.
     *
     * POST /api/roulette/data/import/bulk
     * {
     *   "createSession": true,
     *   "initialBankroll": 1000,
     *   "spins": [
     *     {"number": 17, "winners": [{"playerName": "John", "amountWon": 350}]},
     *     {"number": 32},
     *     {"number": 4}
     *   ]
     * }
     */
    @PostMapping("/import/bulk")
    public ResponseEntity<DataCollectionService.BulkImportResponse> bulkImport(
            @Valid @RequestBody BulkImportRequest request) {
        log.info("Bulk importing {} spins", request.getSpins().size());

        DataCollectionService.BulkImportResponse response = dataCollectionService.bulkImport(request);

        HttpStatus status = response.success() ? HttpStatus.CREATED : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(response);
    }

    // ==================== Export ====================

    /**
     * Export session data as JSON.
     *
     * GET /api/roulette/data/export/{sessionId}?details=true&players=true
     */
    @GetMapping("/export/{sessionId}")
    public ResponseEntity<SessionExportResponse> exportSession(
            @PathVariable Long sessionId,
            @RequestParam(defaultValue = "false") boolean details,
            @RequestParam(defaultValue = "false") boolean players) {
        log.info("Exporting session {}, details={}, players={}", sessionId, details, players);

        SessionExportResponse response = dataCollectionService.exportSession(sessionId, details, players);
        return ResponseEntity.ok(response);
    }

    /**
     * Export session spins as simple array (for backtesting).
     *
     * GET /api/roulette/data/export/{sessionId}/spins
     */
    @GetMapping("/export/{sessionId}/spins")
    public ResponseEntity<List<Integer>> exportSpins(@PathVariable Long sessionId) {
        log.info("Exporting spins for session {}", sessionId);

        List<Integer> spins = dataCollectionService.exportSpinsForBacktest(sessionId);
        return ResponseEntity.ok(spins);
    }

    /**
     * Export session as CSV file download.
     *
     * GET /api/roulette/data/export/{sessionId}/csv
     */
    @GetMapping("/export/{sessionId}/csv")
    public ResponseEntity<String> exportAsCsv(@PathVariable Long sessionId) {
        log.info("Exporting session {} as CSV", sessionId);

        String csv = dataCollectionService.exportSessionAsCsv(sessionId);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv"));
        headers.setContentDispositionFormData("attachment", "session_" + sessionId + ".csv");

        return ResponseEntity.ok()
                .headers(headers)
                .body(csv);
    }

    // ==================== Validation ====================

    /**
     * Validate a list of spin numbers.
     *
     * POST /api/roulette/data/validate
     * [17, 32, 4, 21, 0, 15, 99, -1]
     *
     * Returns list of invalid entries.
     */
    @PostMapping("/validate")
    public ResponseEntity<List<String>> validateSpins(@RequestBody List<Integer> spins) {
        log.debug("Validating {} spins", spins.size());

        List<String> invalid = dataCollectionService.validateSpins(spins);

        if (invalid.isEmpty()) {
            return ResponseEntity.ok(List.of("All " + spins.size() + " spins are valid"));
        }
        return ResponseEntity.ok(invalid);
    }

    // ==================== Quick Stats ====================

    /**
     * Get quick statistics from pasted numbers without saving.
     *
     * POST /api/roulette/data/stats
     * Content-Type: text/plain
     *
     * 17 32 4 21 0 15 19 4 2 ...
     */
    @PostMapping(value = "/stats", consumes = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<ParsedHistoryResponse.QuickStats> getQuickStats(@RequestBody String rawText) {
        log.debug("Calculating quick stats for {} chars", rawText.length());

        ParseHistoryRequest request = ParseHistoryRequest.builder()
                .historyText(rawText)
                .delimiter("auto")
                .build();

        ParsedHistoryResponse response = dataCollectionService.parseHistoryText(request);

        if (response.getSuccess() && response.getStats() != null) {
            return ResponseEntity.ok(response.getStats());
        }

        return ResponseEntity.badRequest().build();
    }
}
