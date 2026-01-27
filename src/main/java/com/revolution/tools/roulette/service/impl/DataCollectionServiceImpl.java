package com.revolution.tools.roulette.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.revolution.tools.roulette.dto.request.BulkImportRequest;
import com.revolution.tools.roulette.dto.request.ParseHistoryRequest;
import com.revolution.tools.roulette.dto.request.RecordPlayerWinRequest;
import com.revolution.tools.roulette.dto.request.RecordSpinRequest;
import com.revolution.tools.roulette.dto.request.StartSessionRequest;
import com.revolution.tools.roulette.dto.response.ParsedHistoryResponse;
import com.revolution.tools.roulette.dto.response.SessionExportResponse;
import com.revolution.tools.roulette.dto.response.SessionResponse;
import com.revolution.tools.roulette.entity.PlayerWinRecord;
import com.revolution.tools.roulette.entity.RouletteSpin;
import com.revolution.tools.roulette.entity.RouletteSession;
import com.revolution.tools.roulette.entity.TrackedPlayer;
import com.revolution.tools.roulette.repository.PlayerWinRecordRepository;
import com.revolution.tools.roulette.repository.RouletteSessionRepository;
import com.revolution.tools.roulette.repository.RouletteSpinRepository;
import com.revolution.tools.roulette.repository.TrackedPlayerRepository;
import com.revolution.tools.roulette.service.DataCollectionService;
import com.revolution.tools.roulette.service.PlayerTrackingService;
import com.revolution.tools.roulette.service.RouletteSessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Implementation of DataCollectionService for parsing and importing spin data.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataCollectionServiceImpl implements DataCollectionService {

    private final RouletteSessionRepository sessionRepository;
    private final RouletteSpinRepository spinRepository;
    private final TrackedPlayerRepository playerRepository;
    private final PlayerWinRecordRepository winRecordRepository;
    private final RouletteSessionService sessionService;
    private final PlayerTrackingService playerTrackingService;
    private final ObjectMapper objectMapper;

    // Red numbers on European roulette wheel
    private static final Set<Integer> RED_NUMBERS = Set.of(
            1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36
    );

    // Pattern to extract numbers from text
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\d+");

    @Override
    public ParsedHistoryResponse parseHistoryText(ParseHistoryRequest request) {
        log.info("Parsing history text, length: {}, delimiter: {}",
                request.getHistoryText().length(), request.getDelimiter());

        try {
            String text = request.getHistoryText().trim();
            List<Integer> spins = new ArrayList<>();
            List<String> invalidEntries = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            String detectedFormat = "auto";

            // Detect and parse based on delimiter
            if ("auto".equalsIgnoreCase(request.getDelimiter())) {
                detectedFormat = detectFormat(text);
            } else {
                detectedFormat = request.getDelimiter();
            }

            // Extract all numbers from text
            Matcher matcher = NUMBER_PATTERN.matcher(text);
            while (matcher.find()) {
                String numStr = matcher.group();
                try {
                    int num = Integer.parseInt(numStr);
                    if (num >= 0 && num <= 36) {
                        spins.add(num);
                    } else {
                        invalidEntries.add(numStr + " (out of range 0-36)");
                    }
                } catch (NumberFormatException e) {
                    invalidEntries.add(numStr);
                }
            }

            if (spins.isEmpty()) {
                return ParsedHistoryResponse.builder()
                        .success(false)
                        .errorMessage("No valid roulette numbers found in text")
                        .spins(Collections.emptyList())
                        .spinCount(0)
                        .build();
            }

            // Reverse if requested
            if (Boolean.TRUE.equals(request.getReverseOrder())) {
                Collections.reverse(spins);
                warnings.add("Order reversed as requested");
            }

            // Check for potential issues
            if (spins.size() < 10) {
                warnings.add("Small sample size (" + spins.size() + " spins). Recommend 100+ for reliable analysis.");
            }

            // Calculate quick stats
            ParsedHistoryResponse.QuickStats stats = calculateQuickStats(spins);

            // Generate backtest-ready JSON
            String backtestJson = spins.toString();

            log.info("Parsed {} spins successfully, {} invalid entries",
                    spins.size(), invalidEntries.size());

            return ParsedHistoryResponse.builder()
                    .success(true)
                    .spins(spins)
                    .spinCount(spins.size())
                    .detectedFormat(detectedFormat)
                    .invalidEntries(invalidEntries)
                    .stats(stats)
                    .warnings(warnings)
                    .backtestReadyJson(backtestJson)
                    .build();

        } catch (Exception e) {
            log.error("Failed to parse history text", e);
            return ParsedHistoryResponse.builder()
                    .success(false)
                    .errorMessage("Parse failed: " + e.getMessage())
                    .spins(Collections.emptyList())
                    .spinCount(0)
                    .build();
        }
    }

    @Override
    public List<Integer> parseNumbers(String rawText) {
        List<Integer> numbers = new ArrayList<>();
        Matcher matcher = NUMBER_PATTERN.matcher(rawText);
        while (matcher.find()) {
            try {
                int num = Integer.parseInt(matcher.group());
                if (num >= 0 && num <= 36) {
                    numbers.add(num);
                }
            } catch (NumberFormatException e) {
                // Skip invalid
            }
        }
        return numbers;
    }

    @Override
    public ParsedHistoryResponse importFromCsv(MultipartFile file) {
        log.info("Importing from CSV: {}", file.getOriginalFilename());

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {

            StringBuilder content = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append("\n");
            }

            ParseHistoryRequest request = ParseHistoryRequest.builder()
                    .historyText(content.toString())
                    .delimiter("auto")
                    .description("Imported from CSV: " + file.getOriginalFilename())
                    .build();

            return parseHistoryText(request);

        } catch (Exception e) {
            log.error("Failed to import CSV", e);
            return ParsedHistoryResponse.builder()
                    .success(false)
                    .errorMessage("CSV import failed: " + e.getMessage())
                    .build();
        }
    }

    @Override
    public ParsedHistoryResponse importFromJson(MultipartFile file) {
        log.info("Importing from JSON: {}", file.getOriginalFilename());

        try {
            JsonNode root = objectMapper.readTree(file.getInputStream());
            List<Integer> spins = new ArrayList<>();

            // Try to find spins array
            JsonNode spinsNode = root.isArray() ? root : root.get("spins");
            if (spinsNode == null) {
                spinsNode = root.get("numbers");
            }
            if (spinsNode == null) {
                spinsNode = root.get("history");
            }

            if (spinsNode != null && spinsNode.isArray()) {
                for (JsonNode node : spinsNode) {
                    if (node.isNumber()) {
                        int num = node.asInt();
                        if (num >= 0 && num <= 36) {
                            spins.add(num);
                        }
                    }
                }
            }

            if (spins.isEmpty()) {
                return ParsedHistoryResponse.builder()
                        .success(false)
                        .errorMessage("No valid spins found in JSON. Expected format: {\"spins\": [17, 32, 4, ...]} or [17, 32, 4, ...]")
                        .build();
            }

            ParsedHistoryResponse.QuickStats stats = calculateQuickStats(spins);

            return ParsedHistoryResponse.builder()
                    .success(true)
                    .spins(spins)
                    .spinCount(spins.size())
                    .detectedFormat("json")
                    .stats(stats)
                    .backtestReadyJson(spins.toString())
                    .build();

        } catch (Exception e) {
            log.error("Failed to import JSON", e);
            return ParsedHistoryResponse.builder()
                    .success(false)
                    .errorMessage("JSON import failed: " + e.getMessage())
                    .build();
        }
    }

    @Override
    @Transactional
    public BulkImportResponse bulkImport(BulkImportRequest request) {
        log.info("Bulk importing {} spins, createSession={}",
                request.getSpins().size(), request.getCreateSession());

        List<String> warnings = new ArrayList<>();
        Long sessionId = null;
        int spinsImported = 0;
        int playersImported = 0;
        int winsImported = 0;

        try {
            // Create session if requested
            if (Boolean.TRUE.equals(request.getCreateSession())) {
                BigDecimal bankroll = request.getInitialBankroll() != null ?
                        request.getInitialBankroll() : BigDecimal.valueOf(1000);

                StartSessionRequest sessionRequest = StartSessionRequest.builder()
                        .initialBankroll(bankroll)
                        .build();

                SessionResponse session = sessionService.startSession(sessionRequest);
                sessionId = session.getId();
                log.info("Created session {} for bulk import", sessionId);
            }

            // Import spins
            for (int i = 0; i < request.getSpins().size(); i++) {
                BulkImportRequest.SpinImport spinImport = request.getSpins().get(i);

                // Validate number
                if (spinImport.getNumber() < 0 || spinImport.getNumber() > 36) {
                    warnings.add("Skipped invalid number at index " + i + ": " + spinImport.getNumber());
                    continue;
                }

                // Record spin if session exists
                if (sessionId != null) {
                    RecordSpinRequest spinRequest = RecordSpinRequest.builder()
                            .spinNumber(spinImport.getNumber())
                            .build();
                    sessionService.recordSpin(sessionId.toString(), spinRequest);
                }
                spinsImported++;

                // Import winners if present
                if (spinImport.getWinners() != null && sessionId != null) {
                    for (BulkImportRequest.WinnerImport winner : spinImport.getWinners()) {
                        try {
                            RecordPlayerWinRequest winRequest = RecordPlayerWinRequest.builder()
                                    .playerName(winner.getPlayerName())
                                    .winningNumber(spinImport.getNumber())
                                    .amountWon(winner.getAmountWon())
                                    .build();

                            playerTrackingService.recordPlayerWin(sessionId, winRequest);
                            winsImported++;
                        } catch (Exception e) {
                            warnings.add("Failed to import winner: " + winner.getPlayerName());
                        }
                    }
                }
            }

            // Count unique players
            if (sessionId != null) {
                playersImported = playerTrackingService.getUniquePlayerCount(sessionId);
            }

            log.info("Bulk import complete: {} spins, {} players, {} wins",
                    spinsImported, playersImported, winsImported);

            return new BulkImportResponse(
                    true,
                    spinsImported,
                    playersImported,
                    winsImported,
                    sessionId,
                    warnings,
                    null
            );

        } catch (Exception e) {
            log.error("Bulk import failed", e);
            return new BulkImportResponse(
                    false,
                    spinsImported,
                    playersImported,
                    winsImported,
                    sessionId,
                    warnings,
                    "Import failed: " + e.getMessage()
            );
        }
    }

    @Override
    @Transactional(readOnly = true)
    public SessionExportResponse exportSession(Long sessionId, boolean includeDetails, boolean includePlayers) {
        log.info("Exporting session {}, details={}, players={}", sessionId, includeDetails, includePlayers);

        RouletteSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Session not found: " + sessionId));

        // Get spins
        List<RouletteSpin> spins = spinRepository.findBySessionIdOrderBySequenceNumber(sessionId);
        List<Integer> spinNumbers = spins.stream()
                .map(RouletteSpin::getSpinNumber)
                .collect(Collectors.toList());

        // Build metadata
        SessionExportResponse.SessionMetadata metadata = SessionExportResponse.SessionMetadata.builder()
                .sessionId(session.getId())
                .sessionUuid(session.getSessionId())
                .startTime(session.getStartTime())
                .endTime(session.getEndTime())
                .initialBankroll(session.getInitialBankroll())
                .finalBankroll(session.getCurrentBankroll())
                .profit(session.getCurrentProfit())
                .totalSpins(session.getTotalSpins())
                .totalWins(session.getTotalWins())
                .totalLosses(session.getTotalLosses())
                .status(session.getStatus().name())
                .build();

        SessionExportResponse.SessionExportResponseBuilder builder = SessionExportResponse.builder()
                .version("1.0")
                .exportedAt(LocalDateTime.now())
                .session(metadata)
                .spins(spinNumbers)
                .backtestFormat(spinNumbers.toString())
                .csvFormat(spinNumbers.stream().map(String::valueOf).collect(Collectors.joining(",")));

        // Include spin details if requested
        if (includeDetails) {
            List<SessionExportResponse.SpinDetail> details = new ArrayList<>();
            for (int i = 0; i < spins.size(); i++) {
                RouletteSpin spin = spins.get(i);
                details.add(SessionExportResponse.SpinDetail.builder()
                        .index(i)
                        .number(spin.getSpinNumber())
                        .color(spin.getColor() != null ? spin.getColor().name() : null)
                        .section(spin.getSection() != null ? spin.getSection().name() : null)
                        .dozen(spin.getDozen())
                        .isEven(spin.getIsEven())
                        .isHigh(spin.getIsHigh())
                        .timestamp(spin.getTimestamp())
                        .build());
            }
            builder.spinDetails(details);
        }

        // Include player data if requested
        if (includePlayers) {
            List<TrackedPlayer> players = playerRepository.findBySessionIdOrderByLastSeenAtDesc(sessionId);
            List<SessionExportResponse.PlayerData> playerData = players.stream()
                    .map(p -> SessionExportResponse.PlayerData.builder()
                            .playerIdentifier(p.getPlayerIdentifier())
                            .totalWins(p.getTotalWinsObserved())
                            .totalAmountWon(p.getTotalAmountWon())
                            .isHighRoller(p.getIsHighRoller())
                            .firstSeen(p.getFirstSeenAt())
                            .lastSeen(p.getLastSeenAt())
                            .build())
                    .collect(Collectors.toList());
            builder.players(playerData);

            // Include win records
            List<PlayerWinRecord> wins = winRecordRepository.findBySessionIdOrderByTimestamp(sessionId);
            List<SessionExportResponse.PlayerWinData> winData = wins.stream()
                    .map(w -> {
                        TrackedPlayer player = playerRepository.findById(w.getPlayerId()).orElse(null);
                        return SessionExportResponse.PlayerWinData.builder()
                                .spinIndex(w.getSequenceInSession())
                                .winningNumber(w.getWinningNumber())
                                .playerName(player != null ? player.getPlayerIdentifier() : "Unknown")
                                .amountWon(w.getAmountWon())
                                .timestamp(w.getTimestamp())
                                .build();
                    })
                    .collect(Collectors.toList());
            builder.playerWins(winData);
        }

        return builder.build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> exportSpinsForBacktest(Long sessionId) {
        List<RouletteSpin> spins = spinRepository.findBySessionIdOrderBySequenceNumber(sessionId);
        return spins.stream()
                .map(RouletteSpin::getSpinNumber)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public String exportSessionAsCsv(Long sessionId) {
        List<RouletteSpin> spins = spinRepository.findBySessionIdOrderBySequenceNumber(sessionId);

        StringBuilder csv = new StringBuilder();
        csv.append("index,number,color,section,dozen,even,high,timestamp\n");

        for (int i = 0; i < spins.size(); i++) {
            RouletteSpin spin = spins.get(i);
            csv.append(i).append(",");
            csv.append(spin.getSpinNumber()).append(",");
            csv.append(spin.getColor() != null ? spin.getColor().name() : "").append(",");
            csv.append(spin.getSection() != null ? spin.getSection().name() : "").append(",");
            csv.append(spin.getDozen() != null ? spin.getDozen() : "").append(",");
            csv.append(spin.getIsEven() != null ? spin.getIsEven() : "").append(",");
            csv.append(spin.getIsHigh() != null ? spin.getIsHigh() : "").append(",");
            csv.append(spin.getTimestamp() != null ? spin.getTimestamp() : "").append("\n");
        }

        return csv.toString();
    }

    @Override
    public List<String> validateSpins(List<Integer> spins) {
        List<String> invalid = new ArrayList<>();
        for (int i = 0; i < spins.size(); i++) {
            Integer spin = spins.get(i);
            if (spin == null) {
                invalid.add("Null at index " + i);
            } else if (spin < 0 || spin > 36) {
                invalid.add(spin + " at index " + i + " (out of range 0-36)");
            }
        }
        return invalid;
    }

    // ==================== Helper Methods ====================

    private String detectFormat(String text) {
        if (text.contains("\n") && !text.contains(",")) {
            return "newline";
        } else if (text.contains(",")) {
            return "comma";
        } else if (text.contains("-") && !text.contains(" ")) {
            return "dash";
        } else if (text.contains(" ")) {
            return "space";
        }
        return "mixed";
    }

    private ParsedHistoryResponse.QuickStats calculateQuickStats(List<Integer> spins) {
        if (spins.isEmpty()) {
            return null;
        }

        // Frequency map
        Map<Integer, Long> frequency = spins.stream()
                .collect(Collectors.groupingBy(n -> n, Collectors.counting()));

        // Top numbers
        Map<Integer, Long> topNumbers = frequency.entrySet().stream()
                .sorted(Map.Entry.<Integer, Long>comparingByValue().reversed())
                .limit(10)
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));

        // Missing numbers
        List<Integer> missing = new ArrayList<>();
        for (int i = 0; i <= 36; i++) {
            if (!frequency.containsKey(i)) {
                missing.add(i);
            }
        }

        // Color distribution
        int red = 0, black = 0, green = 0;
        for (Integer num : spins) {
            if (num == 0) {
                green++;
            } else if (RED_NUMBERS.contains(num)) {
                red++;
            } else {
                black++;
            }
        }

        int total = spins.size();
        ParsedHistoryResponse.ColorDistribution colorDist = ParsedHistoryResponse.ColorDistribution.builder()
                .red(red)
                .black(black)
                .green(green)
                .redPercent(total > 0 ? (red * 100.0 / total) : 0)
                .blackPercent(total > 0 ? (black * 100.0 / total) : 0)
                .greenPercent(total > 0 ? (green * 100.0 / total) : 0)
                .build();

        // Longest repeat
        int longestRepeat = 1;
        int currentRepeat = 1;
        for (int i = 1; i < spins.size(); i++) {
            if (spins.get(i).equals(spins.get(i - 1))) {
                currentRepeat++;
                longestRepeat = Math.max(longestRepeat, currentRepeat);
            } else {
                currentRepeat = 1;
            }
        }

        // Hottest and coldest
        Integer hottest = frequency.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);

        Integer coldest = frequency.entrySet().stream()
                .min(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);

        return ParsedHistoryResponse.QuickStats.builder()
                .topNumbers(topNumbers)
                .missingNumbers(missing)
                .colorDistribution(colorDist)
                .longestRepeat(longestRepeat)
                .hottestNumber(hottest)
                .coldestNumber(coldest)
                .build();
    }
}
