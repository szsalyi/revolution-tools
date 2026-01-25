package com.revolution.tools.roulette.repository;

import com.revolution.tools.roulette.entity.BacktestSession;
import com.revolution.tools.roulette.enums.BacktestStrategy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for BacktestSession entities.
 */
@Repository
public interface BacktestSessionRepository extends JpaRepository<BacktestSession, Long> {

    /**
     * Find all backtests for a specific strategy.
     */
    List<BacktestSession> findByStrategyOrderByCreatedAtDesc(BacktestStrategy strategy);

    /**
     * Find all completed backtests.
     */
    List<BacktestSession> findByStatusOrderByCreatedAtDesc(String status);

    /**
     * Find recent backtests.
     */
    @Query("SELECT b FROM BacktestSession b ORDER BY b.createdAt DESC")
    List<BacktestSession> findRecentBacktests(@Param("limit") int limit);

    /**
     * Find best performing backtest by ROI for a strategy.
     */
    @Query("SELECT b FROM BacktestSession b WHERE b.strategy = :strategy AND b.status = 'COMPLETED' " +
           "ORDER BY b.roiPercent DESC")
    List<BacktestSession> findBestByStrategy(@Param("strategy") BacktestStrategy strategy);

    /**
     * Get average ROI for a strategy.
     */
    @Query("SELECT AVG(b.roiPercent) FROM BacktestSession b WHERE b.strategy = :strategy AND b.status = 'COMPLETED'")
    Double getAverageRoiByStrategy(@Param("strategy") BacktestStrategy strategy);

    /**
     * Get average win rate for a strategy.
     */
    @Query("SELECT AVG(b.winRatePercent) FROM BacktestSession b WHERE b.strategy = :strategy AND b.status = 'COMPLETED'")
    Double getAverageWinRateByStrategy(@Param("strategy") BacktestStrategy strategy);

    /**
     * Compare all strategies by average ROI.
     */
    @Query("SELECT b.strategy, AVG(b.roiPercent), AVG(b.winRatePercent), COUNT(b) " +
           "FROM BacktestSession b WHERE b.status = 'COMPLETED' " +
           "GROUP BY b.strategy ORDER BY AVG(b.roiPercent) DESC")
    List<Object[]> compareStrategies();

    /**
     * Count backtests by status.
     */
    Long countByStatus(String status);
}
