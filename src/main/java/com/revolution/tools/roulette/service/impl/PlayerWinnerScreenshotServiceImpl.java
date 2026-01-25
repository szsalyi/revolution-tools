package com.revolution.tools.roulette.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.revolution.tools.dto.request.ClaudeAnalysisRequest;
import com.revolution.tools.dto.response.ClaudeAnalysisResponse;
import com.revolution.tools.service.ClaudeService;
import com.revolution.tools.roulette.dto.request.RecordPlayerWinRequest;
import com.revolution.tools.roulette.dto.response.TrackedPlayerResponse;
import com.revolution.tools.roulette.service.PlayerTrackingService;
import com.revolution.tools.roulette.service.PlayerWinnerScreenshotService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * AI-powered player winner extraction using Claude Vision.
 * Analyzes Evolution Gaming roulette UI screenshots to identify winners.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlayerWinnerScreenshotServiceImpl implements PlayerWinnerScreenshotService {

    private final ClaudeService claudeService;
    private final PlayerTrackingService playerTrackingService;
    private final ObjectMapper objectMapper;

    @Override
    public WinnerScreenshotAnalysis analyzeScreenshot(MultipartFile screenshot) {
        log.info("Analyzing winner screenshot: {} (size: {} bytes)",
                screenshot.getOriginalFilename(), screenshot.getSize());

        try {
            // Convert image to base64
            byte[] imageBytes = screenshot.getBytes();
            String imageBase64 = Base64.getEncoder().encodeToString(imageBytes);

            // Create AI prompt for winner extraction
            String prompt = buildWinnerExtractionPrompt();

            // Call Claude AI with vision
            ClaudeAnalysisRequest request = ClaudeAnalysisRequest.builder()
                    .prompt(prompt)
                    .systemPrompt("You are an expert at reading Evolution Gaming roulette interfaces and extracting player winner information.")
                    .maxTokens(1500)
                    .temperature(0.0) // Deterministic for data extraction
                    .build();

            ClaudeAnalysisResponse aiResponse = claudeService.analyze(request);

            log.info("Claude AI analysis complete. Response length: {}", aiResponse.getContent().length());

            // Parse AI response into winner data
            return parseWinnersFromAI(aiResponse.getContent());

        } catch (Exception e) {
            log.error("Failed to analyze winner screenshot", e);
            return new WinnerScreenshotAnalysis(
                    false,
                    null,
                    List.of(),
                    List.of(),
                    "Failed to analyze screenshot: " + e.getMessage(),
                    0.0,
                    null
            );
        }
    }

    @Override
    public WinnerScreenshotAnalysis analyzeAndRecordWinners(Long sessionId, MultipartFile screenshot, Integer winningNumber) {
        log.info("Analyzing screenshot and recording winners for session: {}, number: {}", sessionId, winningNumber);

        // First analyze the screenshot
        WinnerScreenshotAnalysis analysis = analyzeScreenshot(screenshot);

        if (!analysis.winnersDetected() || analysis.extractedWinners().isEmpty()) {
            log.warn("No winners detected in screenshot for session: {}", sessionId);
            return analysis;
        }

        // Use the provided winning number or the one from analysis
        Integer finalWinningNumber = winningNumber != null ? winningNumber : analysis.winningNumber();

        if (finalWinningNumber == null) {
            log.warn("No winning number available - cannot record winners");
            return new WinnerScreenshotAnalysis(
                    analysis.winnersDetected(),
                    null,
                    analysis.extractedWinners(),
                    List.of(),
                    "Winners detected but winning number unknown. Please provide the winning number.",
                    analysis.confidence(),
                    analysis.rawAiResponse()
            );
        }

        // Record each winner
        List<TrackedPlayerResponse> recordedPlayers = new ArrayList<>();
        for (ExtractedWinner winner : analysis.extractedWinners()) {
            try {
                RecordPlayerWinRequest request = RecordPlayerWinRequest.builder()
                        .playerName(winner.playerName())
                        .winningNumber(finalWinningNumber)
                        .amountWon(winner.amountWon())
                        .build();

                TrackedPlayerResponse recorded = playerTrackingService.recordPlayerWin(sessionId, request);
                recordedPlayers.add(recorded);
                log.info("Recorded winner from screenshot: {}", winner.playerName());

            } catch (Exception e) {
                log.error("Failed to record winner: {}", winner.playerName(), e);
            }
        }

        return new WinnerScreenshotAnalysis(
                true,
                finalWinningNumber,
                analysis.extractedWinners(),
                recordedPlayers,
                String.format("Recorded %d of %d winners", recordedPlayers.size(), analysis.extractedWinners().size()),
                analysis.confidence(),
                analysis.rawAiResponse()
        );
    }

    /**
     * Build AI prompt for winner extraction from Evolution UI.
     */
    private String buildWinnerExtractionPrompt() {
        return """
                Analyze this Evolution Gaming roulette screenshot and extract player winner information.

                Look for:
                1. The winning number displayed (0-36)
                2. Player names/identifiers shown as winners (usually displayed after a spin)
                3. Win amounts for each player (if visible)

                In Evolution Gaming roulette, winners are typically shown in a list or popup after each spin,
                displaying the player name/identifier and their win amount.

                Return your analysis as a JSON object with this EXACT format:
                {
                  "winningNumber": 17,
                  "winners": [
                    {"playerName": "John_88", "amount": 350.00, "rawText": "John_88 won €350"},
                    {"playerName": "Sarah_K", "amount": 175.50, "rawText": "Sarah_K won €175.50"}
                  ],
                  "confidence": "high",
                  "notes": "Brief description of what you see"
                }

                Important:
                - winningNumber should be 0-36, or null if not visible
                - playerName can be any identifier shown (username, avatar name, partial ID)
                - amount should be the numeric win value, or null if not clearly visible
                - rawText is the exact text you see for reference
                - confidence should be: "high", "medium", or "low"
                - If you cannot clearly identify winners, return empty winners array with low confidence

                Return ONLY the JSON object, no additional text.
                """;
    }

    /**
     * Parse Claude AI response into WinnerScreenshotAnalysis.
     */
    private WinnerScreenshotAnalysis parseWinnersFromAI(String aiResponse) {
        try {
            // Extract JSON from response
            String jsonContent = extractJsonFromResponse(aiResponse);

            // Parse JSON
            JsonNode root = objectMapper.readTree(jsonContent);

            // Extract winning number
            Integer winningNumber = null;
            if (root.has("winningNumber") && !root.get("winningNumber").isNull()) {
                winningNumber = root.get("winningNumber").asInt();
            }

            // Extract winners
            List<ExtractedWinner> extractedWinners = new ArrayList<>();
            JsonNode winnersNode = root.get("winners");
            if (winnersNode != null && winnersNode.isArray()) {
                for (JsonNode winnerNode : winnersNode) {
                    String playerName = winnerNode.has("playerName") ?
                            winnerNode.get("playerName").asText() : null;

                    BigDecimal amount = null;
                    if (winnerNode.has("amount") && !winnerNode.get("amount").isNull()) {
                        amount = BigDecimal.valueOf(winnerNode.get("amount").asDouble());
                    }

                    String rawText = winnerNode.has("rawText") ?
                            winnerNode.get("rawText").asText() : null;

                    if (playerName != null && !playerName.isEmpty()) {
                        extractedWinners.add(new ExtractedWinner(playerName, amount, rawText));
                    }
                }
            }

            String confidence = root.has("confidence") ? root.get("confidence").asText() : "low";
            String notes = root.has("notes") ? root.get("notes").asText() : "Analysis complete";

            double confidenceScore = switch (confidence.toLowerCase()) {
                case "high" -> 0.9;
                case "medium" -> 0.6;
                default -> 0.3;
            };

            boolean winnersDetected = !extractedWinners.isEmpty();

            return new WinnerScreenshotAnalysis(
                    winnersDetected,
                    winningNumber,
                    extractedWinners,
                    List.of(), // Not yet recorded
                    notes,
                    confidenceScore,
                    aiResponse
            );

        } catch (Exception e) {
            log.error("Failed to parse AI response for winners", e);
            return new WinnerScreenshotAnalysis(
                    false,
                    null,
                    List.of(),
                    List.of(),
                    "Failed to parse AI response: " + e.getMessage(),
                    0.0,
                    aiResponse
            );
        }
    }

    /**
     * Extract JSON content from AI response (handles extra text).
     */
    private String extractJsonFromResponse(String response) {
        int startIdx = response.indexOf('{');
        int endIdx = response.lastIndexOf('}');

        if (startIdx >= 0 && endIdx > startIdx) {
            return response.substring(startIdx, endIdx + 1);
        }

        return response;
    }
}
