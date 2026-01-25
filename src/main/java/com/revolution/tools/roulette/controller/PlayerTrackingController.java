package com.revolution.tools.roulette.controller;

import com.revolution.tools.roulette.dto.request.BatchRecordPlayerWinsRequest;
import com.revolution.tools.roulette.dto.request.RecordPlayerWinRequest;
import com.revolution.tools.roulette.dto.response.ContrarianSuggestionResponse;
import com.revolution.tools.roulette.dto.response.CrowdAnalysisResponse;
import com.revolution.tools.roulette.dto.response.TrackedPlayerResponse;
import com.revolution.tools.roulette.enums.BetStrategy;
import com.revolution.tools.roulette.service.ContrarianBetService;
import com.revolution.tools.roulette.service.CrowdAnalysisService;
import com.revolution.tools.roulette.service.PlayerTrackingService;
import com.revolution.tools.roulette.service.PlayerWinnerScreenshotService;
import com.revolution.tools.roulette.service.PlayerWinnerScreenshotService.WinnerScreenshotAnalysis;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * REST controller for player tracking and crowd analysis.
 * Enables tracking visible players from Evolution UI and generating contrarian bets.
 *
 * Flow:
 * 1. Record player wins as you observe them: POST /players/winner
 * 2. Get crowd analysis: GET /crowd-analysis
 * 3. Get contrarian suggestions: GET /suggestions/contrarian
 */
@Slf4j
@RestController
@RequestMapping("/api/roulette/sessions/{sessionId}")
@RequiredArgsConstructor
public class PlayerTrackingController {

    private final PlayerTrackingService playerTrackingService;
    private final CrowdAnalysisService crowdAnalysisService;
    private final ContrarianBetService contrarianBetService;
    private final PlayerWinnerScreenshotService screenshotService;

    // ==================== Player Tracking ====================

    /**
     * Record a player win observed in the Evolution UI.
     *
     * POST /api/roulette/sessions/{sessionId}/players/winner
     * {
     *   "playerName": "John_88",
     *   "winningNumber": 17,
     *   "amountWon": 350.00
     * }
     */
    @PostMapping("/players/winner")
    public ResponseEntity<TrackedPlayerResponse> recordPlayerWin(
            @PathVariable Long sessionId,
            @Valid @RequestBody RecordPlayerWinRequest request) {
        log.info("Recording player win: session={}, player={}, number={}",
                sessionId, request.getPlayerName(), request.getWinningNumber());

        TrackedPlayerResponse response = playerTrackingService.recordPlayerWin(sessionId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Record multiple winners from a single spin.
     *
     * POST /api/roulette/sessions/{sessionId}/players/winners/batch
     * {
     *   "winningNumber": 17,
     *   "winners": [
     *     {"playerName": "John_88", "amountWon": 350.00},
     *     {"playerName": "Sarah_K", "amountWon": 175.00}
     *   ]
     * }
     */
    @PostMapping("/players/winners/batch")
    public ResponseEntity<List<TrackedPlayerResponse>> recordBatchWins(
            @PathVariable Long sessionId,
            @Valid @RequestBody BatchRecordPlayerWinsRequest request) {
        log.info("Recording batch wins: session={}, number={}, count={}",
                sessionId, request.getWinningNumber(), request.getWinners().size());

        List<TrackedPlayerResponse> responses = playerTrackingService.recordBatchPlayerWins(sessionId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(responses);
    }

    /**
     * Get all tracked players for the session.
     *
     * GET /api/roulette/sessions/{sessionId}/players
     */
    @GetMapping("/players")
    public ResponseEntity<List<TrackedPlayerResponse>> getTrackedPlayers(@PathVariable Long sessionId) {
        log.debug("Fetching tracked players for session {}", sessionId);

        List<TrackedPlayerResponse> players = playerTrackingService.getTrackedPlayers(sessionId);
        return ResponseEntity.ok(players);
    }

    /**
     * Get high rollers for the session.
     *
     * GET /api/roulette/sessions/{sessionId}/players/high-rollers
     */
    @GetMapping("/players/high-rollers")
    public ResponseEntity<List<TrackedPlayerResponse>> getHighRollers(@PathVariable Long sessionId) {
        log.debug("Fetching high rollers for session {}", sessionId);

        List<TrackedPlayerResponse> highRollers = playerTrackingService.getHighRollers(sessionId);
        return ResponseEntity.ok(highRollers);
    }

    /**
     * Get a specific player by identifier.
     *
     * GET /api/roulette/sessions/{sessionId}/players/{playerIdentifier}
     */
    @GetMapping("/players/{playerIdentifier}")
    public ResponseEntity<TrackedPlayerResponse> getPlayer(
            @PathVariable Long sessionId,
            @PathVariable String playerIdentifier) {
        log.debug("Fetching player {} for session {}", playerIdentifier, sessionId);

        TrackedPlayerResponse player = playerTrackingService.getPlayer(sessionId, playerIdentifier);
        if (player == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(player);
    }

    /**
     * Update high roller classifications for all players.
     *
     * POST /api/roulette/sessions/{sessionId}/players/update-classifications
     */
    @PostMapping("/players/update-classifications")
    public ResponseEntity<Void> updateClassifications(@PathVariable Long sessionId) {
        log.info("Updating high roller classifications for session {}", sessionId);

        playerTrackingService.updateHighRollerClassifications(sessionId);
        return ResponseEntity.ok().build();
    }

    // ==================== Crowd Analysis ====================

    /**
     * Get crowd betting analysis.
     * Estimates where the crowd is betting based on observed winner patterns.
     *
     * GET /api/roulette/sessions/{sessionId}/crowd-analysis
     */
    @GetMapping("/crowd-analysis")
    public ResponseEntity<CrowdAnalysisResponse> getCrowdAnalysis(@PathVariable Long sessionId) {
        log.info("Analyzing crowd for session {}", sessionId);

        CrowdAnalysisResponse analysis = crowdAnalysisService.analyzeCrowd(sessionId);
        return ResponseEntity.ok(analysis);
    }

    /**
     * Get crowd analysis with custom lookback window.
     *
     * GET /api/roulette/sessions/{sessionId}/crowd-analysis?lookback=20
     */
    @GetMapping("/crowd-analysis/custom")
    public ResponseEntity<CrowdAnalysisResponse> getCrowdAnalysisCustom(
            @PathVariable Long sessionId,
            @RequestParam(defaultValue = "15") int lookback) {
        log.info("Analyzing crowd for session {} with lookback {}", sessionId, lookback);

        CrowdAnalysisResponse analysis = crowdAnalysisService.analyzeCrowd(sessionId, lookback);
        return ResponseEntity.ok(analysis);
    }

    /**
     * Check if enough data exists for crowd analysis.
     *
     * GET /api/roulette/sessions/{sessionId}/crowd-analysis/ready
     */
    @GetMapping("/crowd-analysis/ready")
    public ResponseEntity<Boolean> isCrowdAnalysisReady(@PathVariable Long sessionId) {
        boolean ready = crowdAnalysisService.hasSufficientData(sessionId);
        return ResponseEntity.ok(ready);
    }

    // ==================== Contrarian Suggestions ====================

    /**
     * Get contrarian bet suggestions (anti-crowd).
     * Returns numbers that the crowd appears to be ignoring.
     *
     * GET /api/roulette/sessions/{sessionId}/suggestions/contrarian
     */
    @GetMapping("/suggestions/contrarian")
    public ResponseEntity<ContrarianSuggestionResponse> getContrarianSuggestions(
            @PathVariable Long sessionId) {
        log.info("Generating contrarian suggestions for session {}", sessionId);

        ContrarianSuggestionResponse suggestions = contrarianBetService.generateContrarianBets(sessionId);
        return ResponseEntity.ok(suggestions);
    }

    /**
     * Get contrarian suggestions with specific strategy.
     *
     * GET /api/roulette/sessions/{sessionId}/suggestions/contrarian?strategy=FADE_HIGH_ROLLERS
     *
     * Available strategies:
     * - CONTRARIAN: Bet against crowd positions (default)
     * - FOLLOW_CROWD: Bet with crowd positions
     * - FADE_HIGH_ROLLERS: Specifically bet against high roller positions
     * - FOLLOW_HIGH_ROLLERS: Follow high roller positions
     */
    @GetMapping("/suggestions/contrarian/strategy")
    public ResponseEntity<ContrarianSuggestionResponse> getContrarianSuggestionsWithStrategy(
            @PathVariable Long sessionId,
            @RequestParam(defaultValue = "CONTRARIAN") BetStrategy strategy) {
        log.info("Generating contrarian suggestions for session {} with strategy {}", sessionId, strategy);

        ContrarianSuggestionResponse suggestions = contrarianBetService.generateContrarianBets(sessionId, strategy);
        return ResponseEntity.ok(suggestions);
    }

    /**
     * Get suggestions specifically to fade high rollers.
     *
     * GET /api/roulette/sessions/{sessionId}/suggestions/fade-high-rollers
     */
    @GetMapping("/suggestions/fade-high-rollers")
    public ResponseEntity<ContrarianSuggestionResponse> fadeHighRollers(@PathVariable Long sessionId) {
        log.info("Generating fade high rollers suggestions for session {}", sessionId);

        ContrarianSuggestionResponse suggestions = contrarianBetService.fadeHighRollers(sessionId);
        return ResponseEntity.ok(suggestions);
    }

    /**
     * Get suggestions to follow high rollers.
     *
     * GET /api/roulette/sessions/{sessionId}/suggestions/follow-high-rollers
     */
    @GetMapping("/suggestions/follow-high-rollers")
    public ResponseEntity<ContrarianSuggestionResponse> followHighRollers(@PathVariable Long sessionId) {
        log.info("Generating follow high rollers suggestions for session {}", sessionId);

        ContrarianSuggestionResponse suggestions = contrarianBetService.followHighRollers(sessionId);
        return ResponseEntity.ok(suggestions);
    }

    /**
     * Check if contrarian strategy is viable (enough crowd data).
     *
     * GET /api/roulette/sessions/{sessionId}/suggestions/contrarian/viable
     */
    @GetMapping("/suggestions/contrarian/viable")
    public ResponseEntity<Boolean> isContrarianViable(@PathVariable Long sessionId) {
        boolean viable = contrarianBetService.isContrarianViable(sessionId);
        return ResponseEntity.ok(viable);
    }

    // ==================== Screenshot Analysis ====================

    /**
     * Extract winners from an Evolution UI screenshot using Claude AI Vision.
     * Analyzes the screenshot and returns detected winners without recording them.
     *
     * POST /api/roulette/sessions/{sessionId}/players/from-screenshot
     *
     * @param screenshot Evolution UI screenshot showing winners
     * @return Analysis with extracted winner information
     */
    @PostMapping("/players/from-screenshot")
    public ResponseEntity<WinnerScreenshotAnalysis> analyzeWinnerScreenshot(
            @PathVariable Long sessionId,
            @RequestParam("screenshot") MultipartFile screenshot) {
        log.info("Analyzing winner screenshot for session {}: file={}, size={}",
                sessionId, screenshot.getOriginalFilename(), screenshot.getSize());

        WinnerScreenshotAnalysis analysis = screenshotService.analyzeScreenshot(screenshot);
        return ResponseEntity.ok(analysis);
    }

    /**
     * Extract winners from screenshot and automatically record them.
     *
     * POST /api/roulette/sessions/{sessionId}/players/from-screenshot/record
     *
     * @param screenshot Evolution UI screenshot showing winners
     * @param winningNumber The winning number (required to record wins)
     * @return Analysis with extracted and recorded winners
     */
    @PostMapping("/players/from-screenshot/record")
    public ResponseEntity<WinnerScreenshotAnalysis> analyzeAndRecordWinners(
            @PathVariable Long sessionId,
            @RequestParam("screenshot") MultipartFile screenshot,
            @RequestParam("winningNumber") Integer winningNumber) {
        log.info("Analyzing and recording winners for session {}: file={}, number={}",
                sessionId, screenshot.getOriginalFilename(), winningNumber);

        WinnerScreenshotAnalysis analysis = screenshotService.analyzeAndRecordWinners(
                sessionId, screenshot, winningNumber);

        HttpStatus status = analysis.winnersDetected() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(analysis);
    }
}
