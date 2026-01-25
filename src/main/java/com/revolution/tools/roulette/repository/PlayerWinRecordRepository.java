package com.revolution.tools.roulette.repository;

import com.revolution.tools.roulette.entity.PlayerWinRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for PlayerWinRecord entities.
 */
@Repository
public interface PlayerWinRecordRepository extends JpaRepository<PlayerWinRecord, Long> {

    /**
     * Finds all win records for a session.
     */
    List<PlayerWinRecord> findBySessionIdOrderByTimestampDesc(Long sessionId);

    /**
     * Finds all win records for a player.
     */
    List<PlayerWinRecord> findByPlayerIdOrderByTimestampDesc(Long playerId);

    /**
     * Finds win records for a specific winning number in a session.
     */
    List<PlayerWinRecord> findBySessionIdAndWinningNumber(Long sessionId, Integer winningNumber);

    /**
     * Gets the last N win records for a session.
     */
    @Query(value = "SELECT * FROM player_win_records WHERE session_id = :sessionId ORDER BY timestamp DESC LIMIT :limit", nativeQuery = true)
    List<PlayerWinRecord> findLastNRecords(@Param("sessionId") Long sessionId, @Param("limit") int limit);

    /**
     * Counts how many different players won on a specific number in a session.
     */
    @Query("SELECT COUNT(DISTINCT pwr.playerId) FROM PlayerWinRecord pwr WHERE pwr.sessionId = :sessionId AND pwr.winningNumber = :number")
    Long countPlayersWinningOnNumber(@Param("sessionId") Long sessionId, @Param("number") Integer number);

    /**
     * Gets number frequency from player wins (how many times each number was won on).
     */
    @Query("SELECT pwr.winningNumber, COUNT(pwr) as cnt FROM PlayerWinRecord pwr " +
           "WHERE pwr.sessionId = :sessionId " +
           "GROUP BY pwr.winningNumber " +
           "ORDER BY cnt DESC")
    List<Object[]> getWinningNumberFrequency(@Param("sessionId") Long sessionId);

    /**
     * Gets number frequency from recent player wins.
     */
    @Query(value = "SELECT winning_number, COUNT(*) as cnt FROM player_win_records " +
           "WHERE session_id = :sessionId " +
           "AND sequence_in_session > (SELECT COALESCE(MAX(sequence_in_session), 0) - :lookback FROM player_win_records WHERE session_id = :sessionId) " +
           "GROUP BY winning_number " +
           "ORDER BY cnt DESC", nativeQuery = true)
    List<Object[]> getRecentWinningNumberFrequency(@Param("sessionId") Long sessionId, @Param("lookback") int lookback);

    /**
     * Gets section frequency from player wins.
     */
    @Query("SELECT pwr.section, COUNT(pwr) as cnt FROM PlayerWinRecord pwr " +
           "WHERE pwr.sessionId = :sessionId AND pwr.section IS NOT NULL " +
           "GROUP BY pwr.section " +
           "ORDER BY cnt DESC")
    List<Object[]> getSectionFrequency(@Param("sessionId") Long sessionId);

    /**
     * Counts total win records for a session.
     */
    Long countBySessionId(Long sessionId);

    /**
     * Gets the latest sequence number for a session.
     */
    @Query("SELECT MAX(pwr.sequenceInSession) FROM PlayerWinRecord pwr WHERE pwr.sessionId = :sessionId")
    Integer getLatestSequence(@Param("sessionId") Long sessionId);

    /**
     * Finds all numbers that have been won on in a session.
     */
    @Query("SELECT DISTINCT pwr.winningNumber FROM PlayerWinRecord pwr WHERE pwr.sessionId = :sessionId")
    List<Integer> findAllWonNumbersInSession(@Param("sessionId") Long sessionId);

    /**
     * Finds wins by high rollers for a specific number.
     */
    @Query("SELECT pwr FROM PlayerWinRecord pwr " +
           "JOIN TrackedPlayer tp ON pwr.playerId = tp.id " +
           "WHERE pwr.sessionId = :sessionId AND pwr.winningNumber = :number AND tp.isHighRoller = true")
    List<PlayerWinRecord> findHighRollerWinsOnNumber(@Param("sessionId") Long sessionId, @Param("number") Integer number);
}
