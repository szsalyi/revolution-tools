package com.revolution.tools.roulette.service.impl;

import com.revolution.tools.roulette.dto.response.CrowdAnalysisResponse;
import com.revolution.tools.roulette.entity.CrowdSnapshot;
import com.revolution.tools.roulette.entity.PlayerWinRecord;
import com.revolution.tools.roulette.entity.TrackedPlayer;
import com.revolution.tools.roulette.enums.CrowdSentiment;
import com.revolution.tools.roulette.enums.RouletteSection;
import com.revolution.tools.roulette.repository.CrowdSnapshotRepository;
import com.revolution.tools.roulette.repository.PlayerWinRecordRepository;
import com.revolution.tools.roulette.repository.TrackedPlayerRepository;
import com.revolution.tools.roulette.service.CrowdAnalysisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Implementation of CrowdAnalysisService for analyzing crowd betting patterns.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrowdAnalysisServiceImpl implements CrowdAnalysisService {

    private final PlayerWinRecordRepository winRecordRepository;
    private final TrackedPlayerRepository playerRepository;
    private final CrowdSnapshotRepository snapshotRepository;

    private static final int DEFAULT_LOOKBACK = 15;
    private static final int MIN_PLAYERS_FOR_ANALYSIS = 3;
    private static final int MIN_WINS_FOR_ANALYSIS = 5;

    @Override
    @Transactional(readOnly = true)
    public CrowdAnalysisResponse analyzeCrowd(Long sessionId) {
        return analyzeCrowd(sessionId, DEFAULT_LOOKBACK);
    }

    @Override
    @Transactional(readOnly = true)
    public CrowdAnalysisResponse analyzeCrowd(Long sessionId, int lookbackSpins) {
        log.info("Analyzing crowd for session {} with lookback {}", sessionId, lookbackSpins);

        // Get recent win records
        List<PlayerWinRecord> recentWins = winRecordRepository.findLastNRecords(sessionId, lookbackSpins * 3);
        int playersAnalyzed = playerRepository.countBySessionId(sessionId).intValue();
        int highRollersActive = playerRepository.countBySessionIdAndIsHighRollerTrue(sessionId).intValue();

        // Check if we have enough data
        if (!hasSufficientDataInternal(recentWins, playersAnalyzed)) {
            return buildInsufficientDataResponse(sessionId, playersAnalyzed, recentWins.size());
        }

        // Analyze crowd hot numbers
        List<Integer> crowdHotNumbers = estimateCrowdHotNumbers(sessionId, lookbackSpins);
        List<Integer> crowdColdNumbers = findNeglectedNumbers(sessionId, lookbackSpins);
        List<RouletteSection> crowdHotSections = estimateCrowdSections(sessionId);
        BigDecimal concentrationScore = calculateConcentrationScore(sessionId);
        CrowdSentiment sentiment = determineSentiment(sessionId);

        // Calculate total wins in window
        BigDecimal totalWins = recentWins.stream()
                .map(PlayerWinRecord::getAmountWon)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Build high roller positions
        List<CrowdAnalysisResponse.HighRollerPosition> highRollerPositions = buildHighRollerPositions(sessionId);

        // Determine confidence
        String confidence = determineConfidence(playersAnalyzed, recentWins.size(), concentrationScore);

        // Build reasoning
        String reasoning = buildReasoning(playersAnalyzed, recentWins.size(), crowdHotNumbers, sentiment);

        // Get cold sections
        List<String> crowdColdSections = findColdSections(sessionId, crowdHotSections);

        return CrowdAnalysisResponse.builder()
                .sentiment(sentiment)
                .crowdHotNumbers(crowdHotNumbers)
                .crowdColdNumbers(crowdColdNumbers)
                .crowdHotSections(crowdHotSections.stream().map(Enum::name).collect(Collectors.toList()))
                .crowdColdSections(crowdColdSections)
                .concentrationScore(concentrationScore)
                .confidence(confidence)
                .playersAnalyzed(playersAnalyzed)
                .highRollersActive(highRollersActive)
                .spinsAnalyzed(recentWins.size())
                .totalWinsInWindow(totalWins)
                .reasoning(reasoning)
                .highRollerPositions(highRollerPositions)
                .analyzedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> estimateCrowdHotNumbers(Long sessionId, int lookbackSpins) {
        // Get frequency of winning numbers
        List<Object[]> frequencyData = winRecordRepository.getRecentWinningNumberFrequency(sessionId, lookbackSpins);

        if (frequencyData.isEmpty()) {
            return Collections.emptyList();
        }

        // Numbers with multiple wins indicate crowd betting activity
        return frequencyData.stream()
                .filter(row -> ((Number) row[1]).longValue() >= 2) // At least 2 wins on this number
                .map(row -> ((Number) row[0]).intValue())
                .limit(10)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> findNeglectedNumbers(Long sessionId, int lookbackSpins) {
        // Get all numbers that have been won on
        List<Integer> wonNumbers = winRecordRepository.findAllWonNumbersInSession(sessionId);

        if (wonNumbers.isEmpty()) {
            // No data - return random selection
            List<Integer> allNumbers = IntStream.rangeClosed(0, 36).boxed().collect(Collectors.toList());
            Collections.shuffle(allNumbers);
            return allNumbers.stream().limit(10).sorted().collect(Collectors.toList());
        }

        // Find numbers never won on
        Set<Integer> wonSet = new HashSet<>(wonNumbers);
        List<Integer> neglected = IntStream.rangeClosed(0, 36)
                .filter(num -> !wonSet.contains(num))
                .boxed()
                .collect(Collectors.toList());

        // If too few neglected, add least frequent won numbers
        if (neglected.size() < 5) {
            List<Object[]> frequencyData = winRecordRepository.getWinningNumberFrequency(sessionId);
            // Sort by frequency ascending (least frequent first)
            List<Integer> leastFrequent = frequencyData.stream()
                    .sorted(Comparator.comparingLong(row -> ((Number) row[1]).longValue()))
                    .map(row -> ((Number) row[0]).intValue())
                    .filter(num -> !neglected.contains(num))
                    .limit(10 - neglected.size())
                    .collect(Collectors.toList());
            neglected.addAll(leastFrequent);
        }

        return neglected.stream().limit(10).sorted().collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<RouletteSection> estimateCrowdSections(Long sessionId) {
        List<Object[]> sectionData = winRecordRepository.getSectionFrequency(sessionId);

        if (sectionData.isEmpty()) {
            return Collections.emptyList();
        }

        long totalWins = sectionData.stream()
                .mapToLong(row -> ((Number) row[1]).longValue())
                .sum();

        // Sections with >25% of wins are considered "hot"
        return sectionData.stream()
                .filter(row -> {
                    long count = ((Number) row[1]).longValue();
                    return (count * 100.0 / totalWins) > 25.0;
                })
                .map(row -> (RouletteSection) row[0])
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal calculateConcentrationScore(Long sessionId) {
        List<Object[]> frequencyData = winRecordRepository.getWinningNumberFrequency(sessionId);

        if (frequencyData.isEmpty() || frequencyData.size() < 3) {
            return BigDecimal.ZERO;
        }

        long totalWins = frequencyData.stream()
                .mapToLong(row -> ((Number) row[1]).longValue())
                .sum();

        // Calculate concentration using top 5 numbers
        long topFiveWins = frequencyData.stream()
                .limit(5)
                .mapToLong(row -> ((Number) row[1]).longValue())
                .sum();

        // If top 5 numbers have >50% of wins, concentration is high
        double concentration = (double) topFiveWins / totalWins;

        // Normalize to 0-1 scale (0.14 = even distribution for 5 out of 37, 1.0 = all on 5 numbers)
        double normalizedConcentration = Math.min(1.0, (concentration - 0.14) / 0.86);

        return BigDecimal.valueOf(normalizedConcentration).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    @Transactional(readOnly = true)
    public CrowdSentiment determineSentiment(Long sessionId) {
        List<Object[]> frequencyData = winRecordRepository.getWinningNumberFrequency(sessionId);
        int highRollerCount = playerRepository.countBySessionIdAndIsHighRollerTrue(sessionId).intValue();

        if (frequencyData.isEmpty()) {
            return CrowdSentiment.UNKNOWN;
        }

        // Check high roller dominance
        if (highRollerCount >= 2) {
            // Check if high rollers are winning on concentrated numbers
            List<PlayerWinRecord> highRollerWins = new ArrayList<>();
            for (Object[] row : frequencyData.subList(0, Math.min(3, frequencyData.size()))) {
                int number = ((Number) row[0]).intValue();
                highRollerWins.addAll(winRecordRepository.findHighRollerWinsOnNumber(sessionId, number));
            }
            if (highRollerWins.size() >= 3) {
                return CrowdSentiment.HIGH_ROLLER_DOMINATED;
            }
        }

        BigDecimal concentration = calculateConcentrationScore(sessionId);

        if (concentration.compareTo(BigDecimal.valueOf(0.7)) >= 0) {
            return CrowdSentiment.CONCENTRATED_NUMBERS;
        } else if (concentration.compareTo(BigDecimal.valueOf(0.5)) >= 0) {
            // Check if concentration is in sections
            List<RouletteSection> hotSections = estimateCrowdSections(sessionId);
            if (hotSections.size() >= 2) {
                return CrowdSentiment.CONCENTRATED_SECTIONS;
            }
            return CrowdSentiment.CHASING_HOT;
        } else if (concentration.compareTo(BigDecimal.valueOf(0.3)) >= 0) {
            return CrowdSentiment.CHASING_COLD;
        }

        return CrowdSentiment.SCATTERED;
    }

    @Override
    @Transactional
    public CrowdSnapshot saveSnapshot(Long sessionId, int spinSequence) {
        CrowdAnalysisResponse analysis = analyzeCrowd(sessionId);

        CrowdSnapshot snapshot = CrowdSnapshot.builder()
                .sessionId(sessionId)
                .spinSequence(spinSequence)
                .sentiment(analysis.getSentiment())
                .estimatedHotNumbers(String.join(",", analysis.getCrowdHotNumbers().stream()
                        .map(String::valueOf).collect(Collectors.toList())))
                .estimatedColdNumbers(String.join(",", analysis.getCrowdColdNumbers().stream()
                        .map(String::valueOf).collect(Collectors.toList())))
                .estimatedHotSections(String.join(",", analysis.getCrowdHotSections()))
                .concentrationScore(analysis.getConcentrationScore())
                .playersObserved(analysis.getPlayersAnalyzed())
                .highRollersActive(analysis.getHighRollersActive())
                .totalWinsObserved(analysis.getTotalWinsInWindow())
                .spinsAnalyzed(analysis.getSpinsAnalyzed())
                .timestamp(LocalDateTime.now())
                .build();

        snapshot.calculateConfidence();

        return snapshotRepository.save(snapshot);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CrowdSnapshot> getHistoricalSnapshots(Long sessionId, int limit) {
        return snapshotRepository.findLastNSnapshots(sessionId, limit);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasSufficientData(Long sessionId) {
        int playerCount = playerRepository.countBySessionId(sessionId).intValue();
        long winCount = winRecordRepository.countBySessionId(sessionId);
        return playerCount >= MIN_PLAYERS_FOR_ANALYSIS && winCount >= MIN_WINS_FOR_ANALYSIS;
    }

    private boolean hasSufficientDataInternal(List<PlayerWinRecord> wins, int playerCount) {
        return playerCount >= MIN_PLAYERS_FOR_ANALYSIS && wins.size() >= MIN_WINS_FOR_ANALYSIS;
    }

    private CrowdAnalysisResponse buildInsufficientDataResponse(Long sessionId, int players, int wins) {
        return CrowdAnalysisResponse.builder()
                .sentiment(CrowdSentiment.UNKNOWN)
                .crowdHotNumbers(Collections.emptyList())
                .crowdColdNumbers(Collections.emptyList())
                .crowdHotSections(Collections.emptyList())
                .crowdColdSections(Collections.emptyList())
                .concentrationScore(BigDecimal.ZERO)
                .confidence("LOW")
                .playersAnalyzed(players)
                .highRollersActive(0)
                .spinsAnalyzed(wins)
                .totalWinsInWindow(BigDecimal.ZERO)
                .reasoning(String.format("Insufficient data: need %d+ players (have %d) and %d+ wins (have %d)",
                        MIN_PLAYERS_FOR_ANALYSIS, players, MIN_WINS_FOR_ANALYSIS, wins))
                .highRollerPositions(Collections.emptyList())
                .analyzedAt(LocalDateTime.now())
                .build();
    }

    private List<CrowdAnalysisResponse.HighRollerPosition> buildHighRollerPositions(Long sessionId) {
        List<TrackedPlayer> highRollers = playerRepository
                .findBySessionIdAndIsHighRollerTrueOrderByTotalAmountWonDesc(sessionId);

        return highRollers.stream()
                .map(hr -> {
                    List<PlayerWinRecord> hrWins = winRecordRepository.findByPlayerIdOrderByTimestampDesc(hr.getId());
                    List<Integer> recentNumbers = hrWins.stream()
                            .limit(5)
                            .map(PlayerWinRecord::getWinningNumber)
                            .collect(Collectors.toList());

                    return CrowdAnalysisResponse.HighRollerPosition.builder()
                            .playerId(hr.getPlayerIdentifier())
                            .recentWinningNumbers(recentNumbers)
                            .totalWinAmount(hr.getTotalAmountWon())
                            .estimatedStrategy(estimateStrategy(recentNumbers))
                            .build();
                })
                .collect(Collectors.toList());
    }

    private String estimateStrategy(List<Integer> numbers) {
        if (numbers.isEmpty()) return "UNKNOWN";

        // Check if numbers are neighbors on wheel
        // For simplicity, check if any two are within 5 positions
        Set<Integer> numberSet = new HashSet<>(numbers);
        boolean hasNeighbors = numbers.stream()
                .anyMatch(n -> numberSet.contains((n + 1) % 37) || numberSet.contains((n + 36) % 37));

        if (hasNeighbors) return "SECTION_BETTING";
        if (numbers.size() >= 3) return "SPREAD_BETTING";
        return "STRAIGHT_BETTING";
    }

    private String determineConfidence(int players, int wins, BigDecimal concentration) {
        if (players >= 5 && wins >= 15 && concentration.compareTo(BigDecimal.valueOf(0.5)) >= 0) {
            return "HIGH";
        } else if (players >= 3 && wins >= 8) {
            return "MEDIUM";
        }
        return "LOW";
    }

    private String buildReasoning(int players, int wins, List<Integer> hotNumbers, CrowdSentiment sentiment) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%d players observed over %d recorded wins. ", players, wins));

        if (!hotNumbers.isEmpty()) {
            sb.append(String.format("Crowd hot numbers: %s. ", hotNumbers.toString()));
        }

        switch (sentiment) {
            case CONCENTRATED_NUMBERS:
                sb.append("Crowd is heavily concentrated on specific numbers - strong contrarian opportunity.");
                break;
            case CONCENTRATED_SECTIONS:
                sb.append("Crowd betting is clustered in specific wheel sections.");
                break;
            case HIGH_ROLLER_DOMINATED:
                sb.append("High roller activity dominates - consider fading their positions.");
                break;
            case CHASING_HOT:
                sb.append("Crowd is chasing recent winners.");
                break;
            case SCATTERED:
                sb.append("Crowd bets are scattered - weak contrarian signal.");
                break;
            default:
                sb.append("Insufficient data for reliable crowd analysis.");
        }

        return sb.toString();
    }

    private List<String> findColdSections(Long sessionId, List<RouletteSection> hotSections) {
        Set<RouletteSection> hotSet = new HashSet<>(hotSections);
        return Arrays.stream(RouletteSection.values())
                .filter(s -> !hotSet.contains(s))
                .map(Enum::name)
                .collect(Collectors.toList());
    }
}
