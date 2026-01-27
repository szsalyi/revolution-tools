package com.revolution.tools.roulette.service;

import com.revolution.tools.roulette.dto.request.BacktestRequest;
import com.revolution.tools.roulette.dto.response.BacktestResultResponse;
import com.revolution.tools.roulette.dto.response.StrategyComparisonResponse;
import com.revolution.tools.roulette.enums.BacktestStrategy;

import java.util.List;

/**
 * Service for running backtests against historical spin data.
 * Tests various betting strategies to evaluate their performance.
 */
public interface BacktestService {

    /**
     * Run a backtest with the given configuration.
     *
     * @param request Backtest configuration
     * @return Backtest results
     */
    BacktestResultResponse runBacktest(BacktestRequest request);

    /**
     * Run backtests for all strategies using the same data.
     * Useful for comparing strategies fairly.
     *
     * @param historicalSpins Historical spin data
     * @param request Base configuration (strategy will be overridden)
     * @return Comparison of all strategies
     */
    StrategyComparisonResponse runAllStrategies(List<Integer> historicalSpins, BacktestRequest request);

    /**
     * Get results for a specific backtest.
     *
     * @param backtestId Backtest session ID
     * @return Backtest results
     */
    BacktestResultResponse getBacktestResults(Long backtestId);

    /**
     * Get all backtests for a strategy.
     *
     * @param strategy Strategy type
     * @return List of backtest results
     */
    List<BacktestResultResponse> getBacktestsByStrategy(BacktestStrategy strategy);

    /**
     * Get recent backtests.
     *
     * @param limit Maximum results
     * @return List of recent backtest results
     */
    List<BacktestResultResponse> getRecentBacktests(int limit);

    /**
     * Compare all strategies based on historical backtests.
     *
     * @return Strategy comparison
     */
    StrategyComparisonResponse compareStrategies();

    /**
     * Delete a backtest and its rounds.
     *
     * @param backtestId Backtest session ID
     */
    void deleteBacktest(Long backtestId);

    /**
     * Get bankroll progression data for charting.
     *
     * @param backtestId Backtest session ID
     * @return List of (spinIndex, bankroll) points
     */
    List<BacktestResultResponse.BankrollPoint> getBankrollProgression(Long backtestId);
}
