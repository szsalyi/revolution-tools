package com.revolution.tools.roulette.repository;

import com.revolution.tools.roulette.entity.TrackedPlayer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Repository for TrackedPlayer entities.
 */
@Repository
public interface TrackedPlayerRepository extends JpaRepository<TrackedPlayer, Long> {

    /**
     * Finds all tracked players for a session.
     */
    List<TrackedPlayer> findBySessionIdOrderByLastSeenAtDesc(Long sessionId);

    /**
     * Finds a player by session and identifier.
     */
    Optional<TrackedPlayer> findBySessionIdAndPlayerIdentifier(Long sessionId, String playerIdentifier);

    /**
     * Finds all high rollers for a session.
     */
    List<TrackedPlayer> findBySessionIdAndIsHighRollerTrueOrderByTotalAmountWonDesc(Long sessionId);

    /**
     * Counts unique players in a session.
     */
    Long countBySessionId(Long sessionId);

    /**
     * Counts high rollers in a session.
     */
    Long countBySessionIdAndIsHighRollerTrue(Long sessionId);

    /**
     * Gets the median win amount for a session.
     */
    @Query("SELECT AVG(tp.averageWinAmount) FROM TrackedPlayer tp WHERE tp.sessionId = :sessionId")
    BigDecimal getAverageWinAmountForSession(@Param("sessionId") Long sessionId);

    /**
     * Finds players with most wins.
     */
    @Query("SELECT tp FROM TrackedPlayer tp WHERE tp.sessionId = :sessionId ORDER BY tp.totalWinsObserved DESC")
    List<TrackedPlayer> findMostActivePlayersInSession(@Param("sessionId") Long sessionId);

    /**
     * Finds players seen within the last N spins.
     */
    @Query(value = "SELECT tp.* FROM tracked_players tp " +
           "INNER JOIN player_win_records pwr ON tp.id = pwr.player_id " +
           "WHERE tp.session_id = :sessionId " +
           "AND pwr.sequence_in_session > (SELECT COALESCE(MAX(sequence_in_session), 0) - :lookback FROM player_win_records WHERE session_id = :sessionId) " +
           "GROUP BY tp.id " +
           "ORDER BY MAX(pwr.timestamp) DESC", nativeQuery = true)
    List<TrackedPlayer> findRecentlyActivePlayersInSession(@Param("sessionId") Long sessionId, @Param("lookback") int lookback);
}
