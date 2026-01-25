package com.revolution.tools.roulette.service.impl;

import com.revolution.tools.roulette.dto.BetItem;
import com.revolution.tools.roulette.dto.response.ContrarianSuggestionResponse;
import com.revolution.tools.roulette.dto.response.CrowdAnalysisResponse;
import com.revolution.tools.roulette.entity.TrackedPlayer;
import com.revolution.tools.roulette.enums.BetStrategy;
import com.revolution.tools.roulette.enums.BetType;
import com.revolution.tools.roulette.enums.CrowdSentiment;
import com.revolution.tools.roulette.enums.RouletteSection;
import com.revolution.tools.roulette.repository.TrackedPlayerRepository;
import com.revolution.tools.roulette.service.ContrarianBetService;
import com.revolution.tools.roulette.service.CrowdAnalysisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Implementation of ContrarianBetService for generating anti-crowd bet suggestions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ContrarianBetServiceImpl implements ContrarianBetService {

    private final CrowdAnalysisService crowdAnalysisService;
    private final TrackedPlayerRepository playerRepository;

    private static final int DEFAULT_MAX_NUMBERS = 8;
    private static final BigDecimal DEFAULT_BANKROLL_PERCENT = BigDecimal.valueOf(0.10); // 10%

    // European roulette wheel order
    private static final int[] WHEEL_ORDER = {
            0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10,
            5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26
    };

    @Override
    @Transactional(readOnly = true)
    public ContrarianSuggestionResponse generateContrarianBets(Long sessionId) {
        return generateContrarianBets(sessionId, BetStrategy.CONTRARIAN);
    }

    @Override
    @Transactional(readOnly = true)
    public ContrarianSuggestionResponse generateContrarianBets(Long sessionId, BetStrategy strategy) {
        return generateContrarianBets(sessionId, strategy, DEFAULT_BANKROLL_PERCENT);
    }

    @Override
    @Transactional(readOnly = true)
    public ContrarianSuggestionResponse generateContrarianBets(Long sessionId, BetStrategy strategy,
                                                                BigDecimal bankrollPercent) {
        log.info("Generating contrarian bets for session {} with strategy {}", sessionId, strategy);

        // Get crowd analysis
        CrowdAnalysisResponse crowdAnalysis = crowdAnalysisService.analyzeCrowd(sessionId);

        // Check if we have enough data
        if (!crowdAnalysisService.hasSufficientData(sessionId)) {
            return buildInsufficientDataResponse(strategy);
        }

        List<Integer> primaryNumbers;
        List<Integer> fadeNumbers;
        String reasoning;
        List<String> warnings = new ArrayList<>();

        switch (strategy) {
            case FADE_HIGH_ROLLERS:
                return fadeHighRollers(sessionId);

            case FOLLOW_HIGH_ROLLERS:
                return followHighRollers(sessionId);

            case FOLLOW_CROWD:
                primaryNumbers = crowdAnalysis.getCrowdHotNumbers();
                fadeNumbers = crowdAnalysis.getCrowdColdNumbers();
                reasoning = "Following crowd: betting on numbers with most winner activity.";
                break;

            case CONTRARIAN:
            default:
                primaryNumbers = crowdAnalysis.getCrowdColdNumbers();
                fadeNumbers = crowdAnalysis.getCrowdHotNumbers();
                reasoning = buildContrarianReasoning(crowdAnalysis);
                break;
        }

        // Limit numbers
        primaryNumbers = primaryNumbers.stream().limit(DEFAULT_MAX_NUMBERS).collect(Collectors.toList());

        // Build bet items
        BigDecimal totalStake = BigDecimal.valueOf(100).multiply(bankrollPercent); // Assume 100 unit bankroll
        List<BetItem> betItems = buildBetItems(primaryNumbers, totalStake);

        // Determine confidence
        String confidence = determineConfidence(crowdAnalysis);

        // Add warnings
        if (crowdAnalysis.getSentiment() == CrowdSentiment.SCATTERED) {
            warnings.add("Crowd bets are scattered - contrarian signal is weak");
        }
        if (crowdAnalysis.getHighRollersActive() >= 2) {
            warnings.add("Multiple high rollers active - consider FADE_HIGH_ROLLERS strategy");
        }

        // Get sections
        List<String> recommendedSections = crowdAnalysis.getCrowdColdSections();
        List<String> avoidSections = crowdAnalysis.getCrowdHotSections();

        return ContrarianSuggestionResponse.builder()
                .strategy(strategy)
                .primaryNumbers(primaryNumbers)
                .fadeNumbers(fadeNumbers)
                .betItems(betItems)
                .totalStake(totalStake)
                .recommendedStake(totalStake)
                .confidence(confidence)
                .reasoning(reasoning)
                .recommendedSections(recommendedSections)
                .avoidSections(avoidSections)
                .warnings(warnings)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ContrarianSuggestionResponse fadeHighRollers(Long sessionId) {
        log.info("Generating fade high rollers suggestion for session {}", sessionId);

        CrowdAnalysisResponse crowdAnalysis = crowdAnalysisService.analyzeCrowd(sessionId);

        List<CrowdAnalysisResponse.HighRollerPosition> highRollers = crowdAnalysis.getHighRollerPositions();

        if (highRollers.isEmpty()) {
            return buildNoHighRollerResponse();
        }

        // Collect all high roller winning numbers
        Set<Integer> highRollerNumbers = highRollers.stream()
                .flatMap(hr -> hr.getRecentWinningNumbers().stream())
                .collect(Collectors.toSet());

        // Fade these numbers - bet on everything else
        List<Integer> fadeNumbers = new ArrayList<>(highRollerNumbers);
        List<Integer> primaryNumbers = crowdAnalysis.getCrowdColdNumbers().stream()
                .filter(n -> !highRollerNumbers.contains(n))
                .limit(DEFAULT_MAX_NUMBERS)
                .collect(Collectors.toList());

        // If not enough primary numbers, add from general cold numbers
        if (primaryNumbers.size() < 5) {
            List<Integer> additionalNumbers = crowdAnalysisService.findNeglectedNumbers(sessionId, 15)
                    .stream()
                    .filter(n -> !highRollerNumbers.contains(n) && !primaryNumbers.contains(n))
                    .limit(DEFAULT_MAX_NUMBERS - primaryNumbers.size())
                    .collect(Collectors.toList());
            primaryNumbers.addAll(additionalNumbers);
        }

        BigDecimal totalStake = BigDecimal.valueOf(10);
        List<BetItem> betItems = buildBetItems(primaryNumbers, totalStake);

        ContrarianSuggestionResponse.HighRollerFade highRollerFade =
                ContrarianSuggestionResponse.HighRollerFade.builder()
                        .highRollersDetected(highRollers.size())
                        .highRollerHotNumbers(fadeNumbers)
                        .fadeReasoning(String.format("Fading %d high rollers' positions: %s",
                                highRollers.size(), fadeNumbers))
                        .build();

        return ContrarianSuggestionResponse.builder()
                .strategy(BetStrategy.FADE_HIGH_ROLLERS)
                .primaryNumbers(primaryNumbers)
                .fadeNumbers(fadeNumbers)
                .betItems(betItems)
                .totalStake(totalStake)
                .recommendedStake(totalStake)
                .confidence("MEDIUM")
                .reasoning(String.format("Fading %d high roller(s). Their hot numbers: %s. Betting on neglected numbers.",
                        highRollers.size(), fadeNumbers))
                .highRollerFade(highRollerFade)
                .warnings(Collections.singletonList("High roller fade is experimental"))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ContrarianSuggestionResponse followHighRollers(Long sessionId) {
        log.info("Generating follow high rollers suggestion for session {}", sessionId);

        CrowdAnalysisResponse crowdAnalysis = crowdAnalysisService.analyzeCrowd(sessionId);
        List<CrowdAnalysisResponse.HighRollerPosition> highRollers = crowdAnalysis.getHighRollerPositions();

        if (highRollers.isEmpty()) {
            return buildNoHighRollerResponse();
        }

        // Collect high roller numbers to follow
        List<Integer> primaryNumbers = highRollers.stream()
                .flatMap(hr -> hr.getRecentWinningNumbers().stream())
                .distinct()
                .limit(DEFAULT_MAX_NUMBERS)
                .collect(Collectors.toList());

        // Also get their wheel neighbors
        Set<Integer> withNeighbors = new HashSet<>(primaryNumbers);
        for (Integer num : new ArrayList<>(primaryNumbers)) {
            withNeighbors.addAll(getNeighbors(num, 1));
        }
        primaryNumbers = new ArrayList<>(withNeighbors).stream()
                .limit(DEFAULT_MAX_NUMBERS)
                .collect(Collectors.toList());

        BigDecimal totalStake = BigDecimal.valueOf(10);
        List<BetItem> betItems = buildBetItems(primaryNumbers, totalStake);

        return ContrarianSuggestionResponse.builder()
                .strategy(BetStrategy.FOLLOW_HIGH_ROLLERS)
                .primaryNumbers(primaryNumbers)
                .fadeNumbers(Collections.emptyList())
                .betItems(betItems)
                .totalStake(totalStake)
                .recommendedStake(totalStake)
                .confidence("LOW")
                .reasoning(String.format("Following %d high roller(s). Their winning numbers and neighbors: %s",
                        highRollers.size(), primaryNumbers))
                .warnings(Arrays.asList(
                        "Following high rollers is speculative",
                        "High rollers may have no actual edge"))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> getPureContrarianNumbers(Long sessionId, int maxNumbers) {
        return crowdAnalysisService.findNeglectedNumbers(sessionId, 15)
                .stream()
                .limit(maxNumbers)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getNeglectedSections(Long sessionId) {
        List<RouletteSection> hotSections = crowdAnalysisService.estimateCrowdSections(sessionId);
        Set<RouletteSection> hotSet = new HashSet<>(hotSections);

        return Arrays.stream(RouletteSection.values())
                .filter(s -> !hotSet.contains(s))
                .map(Enum::name)
                .collect(Collectors.toList());
    }

    @Override
    public BigDecimal calculateStakePerNumber(Long sessionId, BigDecimal totalStake, List<Integer> numbers) {
        if (numbers == null || numbers.isEmpty()) {
            return BigDecimal.ZERO;
        }
        return totalStake.divide(BigDecimal.valueOf(numbers.size()), 2, RoundingMode.HALF_UP);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isContrarianViable(Long sessionId) {
        if (!crowdAnalysisService.hasSufficientData(sessionId)) {
            return false;
        }

        CrowdAnalysisResponse analysis = crowdAnalysisService.analyzeCrowd(sessionId);
        BigDecimal concentration = analysis.getConcentrationScore();

        // Contrarian is viable if concentration is at least 0.4 (crowd is somewhat clustered)
        return concentration.compareTo(BigDecimal.valueOf(0.4)) >= 0;
    }

    private List<BetItem> buildBetItems(List<Integer> numbers, BigDecimal totalStake) {
        if (numbers.isEmpty()) {
            return Collections.emptyList();
        }

        BigDecimal stakePerNumber = totalStake.divide(BigDecimal.valueOf(numbers.size()), 2, RoundingMode.HALF_UP);

        return numbers.stream()
                .map(num -> BetItem.builder()
                        .number(num)
                        .stake(stakePerNumber)
                        .betType(BetType.PATTERN_BASED)
                        .source("CONTRARIAN")
                        .tier("contrarian")
                        .build())
                .collect(Collectors.toList());
    }

    private String buildContrarianReasoning(CrowdAnalysisResponse analysis) {
        StringBuilder sb = new StringBuilder();
        sb.append("Contrarian strategy: ");

        switch (analysis.getSentiment()) {
            case CONCENTRATED_NUMBERS:
                sb.append(String.format("Crowd concentrated on %s. Betting on neglected numbers %s.",
                        analysis.getCrowdHotNumbers(), analysis.getCrowdColdNumbers()));
                break;
            case CONCENTRATED_SECTIONS:
                sb.append(String.format("Crowd in sections %s. Betting on cold sections %s.",
                        analysis.getCrowdHotSections(), analysis.getCrowdColdSections()));
                break;
            case HIGH_ROLLER_DOMINATED:
                sb.append("High roller dominated. Fading their positions.");
                break;
            default:
                sb.append("Betting on numbers with minimal crowd activity.");
        }

        return sb.toString();
    }

    private String determineConfidence(CrowdAnalysisResponse analysis) {
        BigDecimal concentration = analysis.getConcentrationScore();

        if (concentration.compareTo(BigDecimal.valueOf(0.7)) >= 0 &&
                analysis.getPlayersAnalyzed() >= 5) {
            return "HIGH";
        } else if (concentration.compareTo(BigDecimal.valueOf(0.5)) >= 0 &&
                analysis.getPlayersAnalyzed() >= 3) {
            return "MEDIUM";
        }
        return "LOW";
    }

    private ContrarianSuggestionResponse buildInsufficientDataResponse(BetStrategy strategy) {
        return ContrarianSuggestionResponse.builder()
                .strategy(strategy)
                .primaryNumbers(Collections.emptyList())
                .fadeNumbers(Collections.emptyList())
                .betItems(Collections.emptyList())
                .totalStake(BigDecimal.ZERO)
                .recommendedStake(BigDecimal.ZERO)
                .confidence("LOW")
                .reasoning("Insufficient crowd data. Need more player observations before contrarian betting.")
                .warnings(Collections.singletonList("Record more player wins to enable contrarian analysis"))
                .build();
    }

    private ContrarianSuggestionResponse buildNoHighRollerResponse() {
        return ContrarianSuggestionResponse.builder()
                .strategy(BetStrategy.FADE_HIGH_ROLLERS)
                .primaryNumbers(Collections.emptyList())
                .fadeNumbers(Collections.emptyList())
                .betItems(Collections.emptyList())
                .totalStake(BigDecimal.ZERO)
                .recommendedStake(BigDecimal.ZERO)
                .confidence("LOW")
                .reasoning("No high rollers detected. Cannot apply high roller fade strategy.")
                .warnings(Collections.singletonList("Use CONTRARIAN strategy instead"))
                .build();
    }

    private List<Integer> getNeighbors(Integer number, int distance) {
        List<Integer> neighbors = new ArrayList<>();

        int position = -1;
        for (int i = 0; i < WHEEL_ORDER.length; i++) {
            if (WHEEL_ORDER[i] == number) {
                position = i;
                break;
            }
        }

        if (position == -1) return neighbors;

        for (int i = -distance; i <= distance; i++) {
            if (i == 0) continue;
            int neighborPosition = (position + i + WHEEL_ORDER.length) % WHEEL_ORDER.length;
            neighbors.add(WHEEL_ORDER[neighborPosition]);
        }

        return neighbors;
    }
}
