package com.revolution.tools.roulette.controller;

import com.revolution.tools.roulette.dto.request.BacktestRequest;
import com.revolution.tools.roulette.dto.response.BacktestResultResponse;
import com.revolution.tools.roulette.dto.response.StrategyComparisonResponse;
import com.revolution.tools.roulette.enums.BacktestStrategy;
import com.revolution.tools.roulette.service.BacktestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * REST controller for backtesting strategies against historical data.
 *
 * Use this to test your contrarian theory:
 * 1. Collect historical spin data from Evolution
 * 2. Run backtests with different strategies
 * 3. Compare results to see if contrarian beats random
 */
@Slf4j
@RestController
@RequestMapping("/api/roulette/backtest")
@RequiredArgsConstructor
public class BacktestController {

    private final BacktestService backtestService;

    /**
     * Run a single backtest with specific strategy.
     *
     * POST /api/roulette/backtest/run
     * {
     *   "strategy": "CONTRARIAN",
     *   "historicalSpins": [17, 32, 4, 21, 17, 0, 15, ...],
     *   "initialBankroll": 1000.00,
     *   "stakePerNumber": 1.00,
     *   "numbersPerBet": 6,
     *   "lookbackSpins": 15
     * }
     */
    @PostMapping("/run")
    public ResponseEntity<BacktestResultResponse> runBacktest(
            @Valid @RequestBody BacktestRequest request) {
        log.info("Running backtest: strategy={}, spins={}",
                request.getStrategy(), request.getHistoricalSpins().size());

        BacktestResultResponse result = backtestService.runBacktest(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    /**
     * Run all strategies against the same data for comparison.
     * This is the key test to see if contrarian beats random.
     *
     * POST /api/roulette/backtest/run-all
     * {
     *   "historicalSpins": [17, 32, 4, 21, 17, 0, 15, ...],
     *   "initialBankroll": 1000.00,
     *   "stakePerNumber": 1.00,
     *   "numbersPerBet": 6
     * }
     */
    @PostMapping("/run-all")
    public ResponseEntity<StrategyComparisonResponse> runAllStrategies(
            @Valid @RequestBody BacktestRequest request) {
        log.info("Running all strategies comparison with {} spins",
                request.getHistoricalSpins().size());

        StrategyComparisonResponse result = backtestService.runAllStrategies(
                request.getHistoricalSpins(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    /**
     * Quick backtest with minimal configuration.
     * Uses default settings: 1000 bankroll, 1 stake, 6 numbers, 15 lookback.
     *
     * POST /api/roulette/backtest/quick?strategy=CONTRARIAN
     * Body: [17, 32, 4, 21, 17, 0, 15, ...]
     */
    @PostMapping("/quick")
    public ResponseEntity<BacktestResultResponse> quickBacktest(
            @RequestParam BacktestStrategy strategy,
            @RequestBody List<Integer> historicalSpins) {
        log.info("Quick backtest: strategy={}, spins={}", strategy, historicalSpins.size());

        BacktestRequest request = BacktestRequest.builder()
                .strategy(strategy)
                .historicalSpins(historicalSpins)
                .initialBankroll(BigDecimal.valueOf(1000))
                .stakePerNumber(BigDecimal.ONE)
                .numbersPerBet(6)
                .lookbackSpins(15)
                .description("Quick backtest: " + strategy)
                .build();

        BacktestResultResponse result = backtestService.runBacktest(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    /**
     * Get results of a specific backtest.
     *
     * GET /api/roulette/backtest/{backtestId}
     */
    @GetMapping("/{backtestId}")
    public ResponseEntity<BacktestResultResponse> getBacktest(@PathVariable Long backtestId) {
        log.debug("Getting backtest: {}", backtestId);

        BacktestResultResponse result = backtestService.getBacktestResults(backtestId);
        return ResponseEntity.ok(result);
    }

    /**
     * Get bankroll progression for charting.
     *
     * GET /api/roulette/backtest/{backtestId}/progression
     */
    @GetMapping("/{backtestId}/progression")
    public ResponseEntity<List<BacktestResultResponse.BankrollPoint>> getBankrollProgression(
            @PathVariable Long backtestId) {
        log.debug("Getting bankroll progression for backtest: {}", backtestId);

        List<BacktestResultResponse.BankrollPoint> progression =
                backtestService.getBankrollProgression(backtestId);
        return ResponseEntity.ok(progression);
    }

    /**
     * Get all backtests for a specific strategy.
     *
     * GET /api/roulette/backtest/strategy/CONTRARIAN
     */
    @GetMapping("/strategy/{strategy}")
    public ResponseEntity<List<BacktestResultResponse>> getBacktestsByStrategy(
            @PathVariable BacktestStrategy strategy) {
        log.debug("Getting backtests for strategy: {}", strategy);

        List<BacktestResultResponse> results = backtestService.getBacktestsByStrategy(strategy);
        return ResponseEntity.ok(results);
    }

    /**
     * Get recent backtests.
     *
     * GET /api/roulette/backtest/recent?limit=10
     */
    @GetMapping("/recent")
    public ResponseEntity<List<BacktestResultResponse>> getRecentBacktests(
            @RequestParam(defaultValue = "10") int limit) {
        log.debug("Getting recent backtests, limit: {}", limit);

        List<BacktestResultResponse> results = backtestService.getRecentBacktests(limit);
        return ResponseEntity.ok(results);
    }

    /**
     * Compare all strategies based on historical backtest data.
     * Shows average performance across all previous backtests.
     *
     * GET /api/roulette/backtest/compare
     */
    @GetMapping("/compare")
    public ResponseEntity<StrategyComparisonResponse> compareStrategies() {
        log.info("Comparing all strategies");

        StrategyComparisonResponse comparison = backtestService.compareStrategies();
        return ResponseEntity.ok(comparison);
    }

    /**
     * Delete a backtest and its round data.
     *
     * DELETE /api/roulette/backtest/{backtestId}
     */
    @DeleteMapping("/{backtestId}")
    public ResponseEntity<Void> deleteBacktest(@PathVariable Long backtestId) {
        log.info("Deleting backtest: {}", backtestId);

        backtestService.deleteBacktest(backtestId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Get available strategies for backtesting.
     *
     * GET /api/roulette/backtest/strategies
     */
    @GetMapping("/strategies")
    public ResponseEntity<BacktestStrategy[]> getAvailableStrategies() {
        return ResponseEntity.ok(BacktestStrategy.values());
    }
}
