package com.revolution.tools.roulette.repository;

import com.revolution.tools.roulette.entity.BacktestRound;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * Repository for BacktestRound entities.
 */
@Repository
public interface BacktestRoundRepository extends JpaRepository<BacktestRound, Long> {

    /**
     * Find all rounds for a backtest session.
     */
    List<BacktestRound> findByBacktestSessionIdOrderBySpinIndex(Long backtestSessionId);

    /**
     * Find winning rounds only.
     */
    List<BacktestRound> findByBacktestSessionIdAndIsWinTrueOrderBySpinIndex(Long backtestSessionId);

    /**
     * Find losing rounds only.
     */
    List<BacktestRound> findByBacktestSessionIdAndIsWinFalseOrderBySpinIndex(Long backtestSessionId);

    /**
     * Count wins for a session.
     */
    Long countByBacktestSessionIdAndIsWinTrue(Long backtestSessionId);

    /**
     * Count losses for a session.
     */
    Long countByBacktestSessionIdAndIsWinFalse(Long backtestSessionId);

    /**
     * Get total profit for a session.
     */
    @Query("SELECT SUM(r.profitLoss) FROM BacktestRound r WHERE r.backtestSessionId = :sessionId")
    BigDecimal getTotalProfit(@Param("sessionId") Long backtestSessionId);

    /**
     * Get total wagered for a session.
     */
    @Query("SELECT SUM(r.stake) FROM BacktestRound r WHERE r.backtestSessionId = :sessionId")
    BigDecimal getTotalWagered(@Param("sessionId") Long backtestSessionId);

    /**
     * Get total payout for a session.
     */
    @Query("SELECT SUM(r.payout) FROM BacktestRound r WHERE r.backtestSessionId = :sessionId")
    BigDecimal getTotalPayout(@Param("sessionId") Long backtestSessionId);

    /**
     * Get peak bankroll for a session.
     */
    @Query("SELECT MAX(r.bankrollAfter) FROM BacktestRound r WHERE r.backtestSessionId = :sessionId")
    BigDecimal getPeakBankroll(@Param("sessionId") Long backtestSessionId);

    /**
     * Get lowest bankroll for a session.
     */
    @Query("SELECT MIN(r.bankrollAfter) FROM BacktestRound r WHERE r.backtestSessionId = :sessionId")
    BigDecimal getLowestBankroll(@Param("sessionId") Long backtestSessionId);

    /**
     * Get rounds where a specific number was bet on.
     */
    @Query("SELECT r FROM BacktestRound r WHERE r.backtestSessionId = :sessionId " +
           "AND r.betNumbers LIKE %:number%")
    List<BacktestRound> findRoundsWithNumber(@Param("sessionId") Long backtestSessionId,
                                              @Param("number") String number);

    /**
     * Get bankroll progression (every Nth round for charting).
     */
    @Query("SELECT r.spinIndex, r.bankrollAfter FROM BacktestRound r " +
           "WHERE r.backtestSessionId = :sessionId ORDER BY r.spinIndex")
    List<Object[]> getBankrollProgression(@Param("sessionId") Long backtestSessionId);

    /**
     * Delete all rounds for a session.
     */
    void deleteByBacktestSessionId(Long backtestSessionId);

    /**
     * Get average numbers hit when winning.
     */
    @Query("SELECT AVG(r.numbersHit) FROM BacktestRound r " +
           "WHERE r.backtestSessionId = :sessionId AND r.isWin = true")
    Double getAverageNumbersHitOnWin(@Param("sessionId") Long backtestSessionId);
}
