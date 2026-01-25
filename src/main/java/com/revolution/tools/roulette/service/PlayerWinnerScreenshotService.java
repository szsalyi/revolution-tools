package com.revolution.tools.roulette.service;

import com.revolution.tools.roulette.dto.response.TrackedPlayerResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Service for extracting player winner information from Evolution UI screenshots.
 * Uses Claude AI Vision to analyze screenshots and identify winners.
 */
public interface PlayerWinnerScreenshotService {

    /**
     * Analyze a screenshot to extract winner information.
     *
     * @param screenshot The Evolution UI screenshot
     * @return Analysis result with extracted winners
     */
    WinnerScreenshotAnalysis analyzeScreenshot(MultipartFile screenshot);

    /**
     * Analyze a screenshot and automatically record the winners.
     *
     * @param sessionId Session ID
     * @param screenshot The Evolution UI screenshot
     * @param winningNumber The winning number (if known)
     * @return Analysis result with recorded winners
     */
    WinnerScreenshotAnalysis analyzeAndRecordWinners(Long sessionId, MultipartFile screenshot, Integer winningNumber);

    /**
     * Result of screenshot analysis for player winners.
     */
    record WinnerScreenshotAnalysis(
            boolean winnersDetected,
            Integer winningNumber,
            List<ExtractedWinner> extractedWinners,
            List<TrackedPlayerResponse> recordedPlayers,
            String analysisNotes,
            double confidence,
            String rawAiResponse
    ) {}

    /**
     * Extracted winner information from screenshot.
     */
    record ExtractedWinner(
            String playerName,
            java.math.BigDecimal amountWon,
            String rawText
    ) {}
}
