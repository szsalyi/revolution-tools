package com.revolution.tools.roulette.service.impl;

import com.revolution.tools.roulette.dto.request.BacktestRequest;
import com.revolution.tools.roulette.dto.response.BacktestResultResponse;
import com.revolution.tools.roulette.dto.response.StrategyComparisonResponse;
import com.revolution.tools.roulette.entity.BacktestRound;
import com.revolution.tools.roulette.entity.BacktestSession;
import com.revolution.tools.roulette.enums.BacktestStrategy;
import com.revolution.tools.roulette.repository.BacktestRoundRepository;
import com.revolution.tools.roulette.repository.BacktestSessionRepository;
import com.revolution.tools.roulette.service.BacktestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Implementation of BacktestService for running strategy simulations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BacktestServiceImpl implements BacktestService {

    private final BacktestSessionRepository sessionRepository;
    private final BacktestRoundRepository roundRepository;

    // European roulette wheel order
    private static final int[] WHEEL_ORDER = {
            0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10,
            5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26
    };

    private final Random random = new Random();

    @Override
    @Transactional
    public BacktestResultResponse runBacktest(BacktestRequest request) {
        log.info("Starting backtest: strategy={}, spins={}, bankroll={}",
                request.getStrategy(), request.getHistoricalSpins().size(), request.getInitialBankroll());

        long startTime = System.currentTimeMillis();

        // Create session
        BacktestSession session = BacktestSession.builder()
                .strategy(request.getStrategy())
                .description(request.getDescription())
                .initialBankroll(request.getInitialBankroll())
                .stakePerBet(request.getStakePerNumber().multiply(BigDecimal.valueOf(request.getNumbersPerBet())))
                .numbersPerBet(request.getNumbersPerBet())
                .lookbackSpins(request.getLookbackSpins())
                .totalSpins(request.getHistoricalSpins().size())
                .build();

        session = sessionRepository.save(session);

        try {
            // Run simulation
            SimulationResult result = runSimulation(session, request);

            // Update session with results
            session.setFinalBankroll(result.finalBankroll);
            session.setWins(result.wins);
            session.setLosses(result.losses);
            session.setTotalWagered(result.totalWagered);
            session.setTotalWon(result.totalPayout);
            session.setPeakBankroll(result.peakBankroll);
            session.setLowestBankroll(result.lowestBankroll);
            session.setLongestWinStreak(result.longestWinStreak);
            session.setLongestLoseStreak(result.longestLoseStreak);
            session.setAvgNumbersHit(result.avgNumbersHit);
            session.setBettingSpins(result.bettingSpins);
            session.setExecutionTimeMs(System.currentTimeMillis() - startTime);
            session.markCompleted();

            session = sessionRepository.save(session);

            // Save rounds if requested
            if (Boolean.TRUE.equals(request.getSaveRoundDetails()) && !result.rounds.isEmpty()) {
                roundRepository.saveAll(result.rounds);
            }

            log.info("Backtest completed: id={}, profit={}, roi={}%, wins={}, losses={}",
                    session.getId(), session.getTotalProfit(), session.getRoiPercent(),
                    session.getWins(), session.getLosses());

            return mapToResponse(session);

        } catch (Exception e) {
            log.error("Backtest failed", e);
            session.markFailed(e.getMessage());
            sessionRepository.save(session);
            throw new RuntimeException("Backtest failed: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public StrategyComparisonResponse runAllStrategies(List<Integer> historicalSpins, BacktestRequest baseRequest) {
        log.info("Running all strategies comparison with {} spins", historicalSpins.size());

        List<BacktestStrategy> strategies = Arrays.asList(
                BacktestStrategy.HOT_NUMBERS,
                BacktestStrategy.COLD_NUMBERS,
                BacktestStrategy.CONTRARIAN,
                BacktestStrategy.RANDOM,
                BacktestStrategy.NEIGHBOR_BETTING,
                BacktestStrategy.SECTION_BETTING
        );

        List<BacktestResultResponse> results = new ArrayList<>();

        for (BacktestStrategy strategy : strategies) {
            try {
                BacktestRequest request = BacktestRequest.builder()
                        .strategy(strategy)
                        .historicalSpins(historicalSpins)
                        .initialBankroll(baseRequest.getInitialBankroll())
                        .stakePerNumber(baseRequest.getStakePerNumber())
                        .numbersPerBet(baseRequest.getNumbersPerBet())
                        .lookbackSpins(baseRequest.getLookbackSpins())
                        .description("Comparison run: " + strategy)
                        .saveRoundDetails(false) // Don't save rounds for comparison runs
                        .build();

                results.add(runBacktest(request));
            } catch (Exception e) {
                log.warn("Strategy {} failed: {}", strategy, e.getMessage());
            }
        }

        return buildComparisonFromResults(results);
    }

    @Override
    @Transactional(readOnly = true)
    public BacktestResultResponse getBacktestResults(Long backtestId) {
        BacktestSession session = sessionRepository.findById(backtestId)
                .orElseThrow(() -> new IllegalArgumentException("Backtest not found: " + backtestId));
        return mapToResponse(session);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BacktestResultResponse> getBacktestsByStrategy(BacktestStrategy strategy) {
        return sessionRepository.findByStrategyOrderByCreatedAtDesc(strategy)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BacktestResultResponse> getRecentBacktests(int limit) {
        return sessionRepository.findByStatusOrderByCreatedAtDesc("COMPLETED")
                .stream()
                .limit(limit)
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public StrategyComparisonResponse compareStrategies() {
        List<Object[]> data = sessionRepository.compareStrategies();

        List<StrategyComparisonResponse.StrategySummary> summaries = new ArrayList<>();
        int rank = 1;

        for (Object[] row : data) {
            BacktestStrategy strategy = (BacktestStrategy) row[0];
            Double avgRoi = (Double) row[1];
            Double avgWinRate = (Double) row[2];
            Long count = (Long) row[3];

            StrategyComparisonResponse.StrategySummary summary = StrategyComparisonResponse.StrategySummary.builder()
                    .strategy(strategy)
                    .backtestCount(count.intValue())
                    .avgRoiPercent(avgRoi != null ? BigDecimal.valueOf(avgRoi) : null)
                    .avgWinRatePercent(avgWinRate != null ? BigDecimal.valueOf(avgWinRate) : null)
                    .rank(rank++)
                    .build();

            summaries.add(summary);
        }

        StrategyComparisonResponse response = StrategyComparisonResponse.builder()
                .strategies(summaries)
                .bestStrategy(summaries.isEmpty() ? null : summaries.get(0).getStrategy())
                .worstStrategy(summaries.isEmpty() ? null : summaries.get(summaries.size() - 1).getStrategy())
                .build();

        response.buildAnalysis();
        return response;
    }

    @Override
    @Transactional
    public void deleteBacktest(Long backtestId) {
        roundRepository.deleteByBacktestSessionId(backtestId);
        sessionRepository.deleteById(backtestId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BacktestResultResponse.BankrollPoint> getBankrollProgression(Long backtestId) {
        List<Object[]> data = roundRepository.getBankrollProgression(backtestId);

        return data.stream()
                .map(row -> BacktestResultResponse.BankrollPoint.builder()
                        .spinIndex((Integer) row[0])
                        .bankroll((BigDecimal) row[1])
                        .build())
                .collect(Collectors.toList());
    }

    // ==================== Simulation Logic ====================

    private SimulationResult runSimulation(BacktestSession session, BacktestRequest request) {
        List<Integer> spins = request.getHistoricalSpins();
        int lookback = request.getLookbackSpins();

        SimulationResult result = new SimulationResult();
        result.rounds = new ArrayList<>();

        BigDecimal bankroll = request.getInitialBankroll();
        BigDecimal stakePerNumber = request.getStakePerNumber();
        int numbersPerBet = request.getNumbersPerBet();

        result.peakBankroll = bankroll;
        result.lowestBankroll = bankroll;

        int currentWinStreak = 0;
        int currentLoseStreak = 0;
        int totalNumbersHit = 0;
        int totalWinningRounds = 0;

        // Simulated crowd tracking for contrarian testing
        Map<Integer, Integer> simulatedCrowdHits = new HashMap<>();

        for (int i = lookback; i < spins.size(); i++) {
            int winningNumber = spins.get(i);
            List<Integer> history = spins.subList(Math.max(0, i - lookback), i);

            // Update simulated crowd (winners on each number)
            updateSimulatedCrowd(simulatedCrowdHits, history);

            // Get bet numbers based on strategy
            List<Integer> betNumbers = selectNumbers(
                    request.getStrategy(),
                    history,
                    simulatedCrowdHits,
                    numbersPerBet
            );

            // Create round
            BacktestRound round = BacktestRound.builder()
                    .backtestSessionId(session.getId())
                    .spinIndex(i)
                    .winningNumber(winningNumber)
                    .betNumbers(betNumbers.stream().map(String::valueOf).collect(Collectors.joining(",")))
                    .build();

            // Calculate result
            round.calculateResult(stakePerNumber);

            // Update bankroll
            bankroll = bankroll.add(round.getProfitLoss());
            round.setBankrollAfter(bankroll);

            // Track metrics
            result.totalWagered = result.totalWagered.add(round.getStake());
            result.totalPayout = result.totalPayout.add(round.getPayout());

            if (Boolean.TRUE.equals(round.getIsWin())) {
                result.wins++;
                currentWinStreak++;
                currentLoseStreak = 0;
                totalNumbersHit += round.getNumbersHit();
                totalWinningRounds++;
                result.longestWinStreak = Math.max(result.longestWinStreak, currentWinStreak);
            } else {
                result.losses++;
                currentLoseStreak++;
                currentWinStreak = 0;
                result.longestLoseStreak = Math.max(result.longestLoseStreak, currentLoseStreak);
            }

            // Track peak/low
            if (bankroll.compareTo(result.peakBankroll) > 0) {
                result.peakBankroll = bankroll;
            }
            if (bankroll.compareTo(result.lowestBankroll) < 0) {
                result.lowestBankroll = bankroll;
            }

            result.rounds.add(round);
            result.bettingSpins++;

            // Stop if bankrupt
            if (bankroll.compareTo(stakePerNumber.multiply(BigDecimal.valueOf(numbersPerBet))) < 0) {
                log.warn("Bankrupt at spin {}! Final bankroll: {}", i, bankroll);
                break;
            }
        }

        result.finalBankroll = bankroll;
        if (totalWinningRounds > 0) {
            result.avgNumbersHit = BigDecimal.valueOf(totalNumbersHit)
                    .divide(BigDecimal.valueOf(totalWinningRounds), 2, RoundingMode.HALF_UP);
        }

        return result;
    }

    /**
     * Select numbers to bet on based on strategy.
     */
    private List<Integer> selectNumbers(BacktestStrategy strategy, List<Integer> history,
                                         Map<Integer, Integer> crowdHits, int count) {
        switch (strategy) {
            case HOT_NUMBERS:
                return selectHotNumbers(history, count);

            case COLD_NUMBERS:
                return selectColdNumbers(history, count);

            case CONTRARIAN:
                return selectContrarianNumbers(crowdHits, count);

            case FOLLOW_CROWD:
                return selectCrowdNumbers(crowdHits, count);

            case NEIGHBOR_BETTING:
                return selectNeighborNumbers(history, count);

            case SECTION_BETTING:
                return selectSectionNumbers(history, count);

            case RANDOM:
            default:
                return selectRandomNumbers(count);
        }
    }

    private List<Integer> selectHotNumbers(List<Integer> history, int count) {
        Map<Integer, Long> freq = history.stream()
                .collect(Collectors.groupingBy(n -> n, Collectors.counting()));

        return freq.entrySet().stream()
                .sorted(Map.Entry.<Integer, Long>comparingByValue().reversed())
                .map(Map.Entry::getKey)
                .limit(count)
                .collect(Collectors.toList());
    }

    private List<Integer> selectColdNumbers(List<Integer> history, int count) {
        Set<Integer> appeared = new HashSet<>(history);
        List<Integer> cold = IntStream.rangeClosed(0, 36)
                .filter(n -> !appeared.contains(n))
                .boxed()
                .collect(Collectors.toList());

        if (cold.size() < count) {
            // Add least frequent if not enough cold
            Map<Integer, Long> freq = history.stream()
                    .collect(Collectors.groupingBy(n -> n, Collectors.counting()));

            List<Integer> leastFrequent = freq.entrySet().stream()
                    .sorted(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .filter(n -> !cold.contains(n))
                    .limit(count - cold.size())
                    .collect(Collectors.toList());

            cold.addAll(leastFrequent);
        }

        Collections.shuffle(cold);
        return cold.stream().limit(count).collect(Collectors.toList());
    }

    private List<Integer> selectContrarianNumbers(Map<Integer, Integer> crowdHits, int count) {
        // Contrarian: bet on numbers with LEAST crowd activity
        if (crowdHits.isEmpty()) {
            return selectRandomNumbers(count);
        }

        // Find numbers the crowd is NOT hitting
        Set<Integer> crowdNumbers = crowdHits.keySet();
        List<Integer> contrarian = IntStream.rangeClosed(0, 36)
                .filter(n -> !crowdNumbers.contains(n))
                .boxed()
                .collect(Collectors.toList());

        if (contrarian.size() < count) {
            // Add least popular crowd numbers
            List<Integer> leastPopular = crowdHits.entrySet().stream()
                    .sorted(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .filter(n -> !contrarian.contains(n))
                    .limit(count - contrarian.size())
                    .collect(Collectors.toList());

            contrarian.addAll(leastPopular);
        }

        Collections.shuffle(contrarian);
        return contrarian.stream().limit(count).collect(Collectors.toList());
    }

    private List<Integer> selectCrowdNumbers(Map<Integer, Integer> crowdHits, int count) {
        // Follow crowd: bet on numbers with MOST crowd activity
        if (crowdHits.isEmpty()) {
            return selectRandomNumbers(count);
        }

        return crowdHits.entrySet().stream()
                .sorted(Map.Entry.<Integer, Integer>comparingByValue().reversed())
                .map(Map.Entry::getKey)
                .limit(count)
                .collect(Collectors.toList());
    }

    private List<Integer> selectNeighborNumbers(List<Integer> history, int count) {
        if (history.isEmpty()) {
            return selectRandomNumbers(count);
        }

        // Get neighbors of recent numbers
        int lastNumber = history.get(history.size() - 1);
        Set<Integer> neighbors = new HashSet<>();
        neighbors.add(lastNumber);

        int pos = findWheelPosition(lastNumber);
        for (int d = 1; d <= 3; d++) {
            neighbors.add(WHEEL_ORDER[(pos + d) % WHEEL_ORDER.length]);
            neighbors.add(WHEEL_ORDER[(pos - d + WHEEL_ORDER.length) % WHEEL_ORDER.length]);
        }

        List<Integer> result = new ArrayList<>(neighbors);
        while (result.size() < count) {
            result.add(random.nextInt(37));
        }

        return result.stream().distinct().limit(count).collect(Collectors.toList());
    }

    private List<Integer> selectSectionNumbers(List<Integer> history, int count) {
        if (history.isEmpty()) {
            return selectRandomNumbers(count);
        }

        // Find hot section
        Map<Integer, Long> sectionCounts = new HashMap<>();
        for (int num : history) {
            int section = findWheelPosition(num) / 9; // Divide wheel into 4 sections
            sectionCounts.merge(section, 1L, Long::sum);
        }

        int hotSection = sectionCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(0);

        // Get numbers in hot section
        List<Integer> sectionNumbers = new ArrayList<>();
        for (int i = hotSection * 9; i < Math.min((hotSection + 1) * 9, WHEEL_ORDER.length); i++) {
            sectionNumbers.add(WHEEL_ORDER[i]);
        }

        Collections.shuffle(sectionNumbers);
        return sectionNumbers.stream().limit(count).collect(Collectors.toList());
    }

    private List<Integer> selectRandomNumbers(int count) {
        Set<Integer> numbers = new HashSet<>();
        while (numbers.size() < count) {
            numbers.add(random.nextInt(37));
        }
        return new ArrayList<>(numbers);
    }

    private void updateSimulatedCrowd(Map<Integer, Integer> crowdHits, List<Integer> history) {
        // Simulate crowd: assume players bet on recent winners (chasing)
        crowdHits.clear();
        for (int num : history) {
            crowdHits.merge(num, 1, Integer::sum);
        }
    }

    private int findWheelPosition(int number) {
        for (int i = 0; i < WHEEL_ORDER.length; i++) {
            if (WHEEL_ORDER[i] == number) return i;
        }
        return 0;
    }

    private BacktestResultResponse mapToResponse(BacktestSession session) {
        BacktestResultResponse response = BacktestResultResponse.builder()
                .backtestId(session.getId())
                .strategy(session.getStrategy())
                .description(session.getDescription())
                .status(session.getStatus())
                .initialBankroll(session.getInitialBankroll())
                .stakePerBet(session.getStakePerBet())
                .numbersPerBet(session.getNumbersPerBet())
                .lookbackSpins(session.getLookbackSpins())
                .totalSpins(session.getTotalSpins())
                .bettingSpins(session.getBettingSpins())
                .finalBankroll(session.getFinalBankroll())
                .totalProfit(session.getTotalProfit())
                .roiPercent(session.getRoiPercent())
                .wins(session.getWins())
                .losses(session.getLosses())
                .winRatePercent(session.getWinRatePercent())
                .totalWagered(session.getTotalWagered())
                .totalWon(session.getTotalWon())
                .peakBankroll(session.getPeakBankroll())
                .lowestBankroll(session.getLowestBankroll())
                .maxDrawdownPercent(session.getMaxDrawdownPercent())
                .longestWinStreak(session.getLongestWinStreak())
                .longestLoseStreak(session.getLongestLoseStreak())
                .avgNumbersHit(session.getAvgNumbersHit())
                .executionTimeMs(session.getExecutionTimeMs())
                .createdAt(session.getCreatedAt())
                .completedAt(session.getCompletedAt())
                .errorMessage(session.getErrorMessage())
                .build();

        response.calculatePerformanceRating();
        return response;
    }

    private StrategyComparisonResponse buildComparisonFromResults(List<BacktestResultResponse> results) {
        List<StrategyComparisonResponse.StrategySummary> summaries = results.stream()
                .sorted((a, b) -> {
                    if (a.getRoiPercent() == null) return 1;
                    if (b.getRoiPercent() == null) return -1;
                    return b.getRoiPercent().compareTo(a.getRoiPercent());
                })
                .map(r -> StrategyComparisonResponse.StrategySummary.builder()
                        .strategy(r.getStrategy())
                        .backtestCount(1)
                        .avgRoiPercent(r.getRoiPercent())
                        .avgWinRatePercent(r.getWinRatePercent())
                        .totalWins(r.getWins())
                        .totalLosses(r.getLosses())
                        .performanceRating(r.getPerformanceRating())
                        .build())
                .collect(Collectors.toList());

        // Assign ranks
        for (int i = 0; i < summaries.size(); i++) {
            summaries.get(i).setRank(i + 1);
        }

        StrategyComparisonResponse response = StrategyComparisonResponse.builder()
                .strategies(summaries)
                .bestStrategy(summaries.isEmpty() ? null : summaries.get(0).getStrategy())
                .worstStrategy(summaries.isEmpty() ? null : summaries.get(summaries.size() - 1).getStrategy())
                .build();

        response.buildAnalysis();
        return response;
    }

    /**
     * Internal class to hold simulation results.
     */
    private static class SimulationResult {
        BigDecimal finalBankroll = BigDecimal.ZERO;
        BigDecimal totalWagered = BigDecimal.ZERO;
        BigDecimal totalPayout = BigDecimal.ZERO;
        BigDecimal peakBankroll = BigDecimal.ZERO;
        BigDecimal lowestBankroll = BigDecimal.ZERO;
        BigDecimal avgNumbersHit = BigDecimal.ZERO;
        int wins = 0;
        int losses = 0;
        int bettingSpins = 0;
        int longestWinStreak = 0;
        int longestLoseStreak = 0;
        List<BacktestRound> rounds = new ArrayList<>();
    }
}
