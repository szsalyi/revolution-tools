package com.revolution.tools.roulette.repository;

import com.revolution.tools.roulette.entity.CrowdSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for CrowdSnapshot entities.
 */
@Repository
public interface CrowdSnapshotRepository extends JpaRepository<CrowdSnapshot, Long> {

    /**
     * Finds all snapshots for a session ordered by time.
     */
    List<CrowdSnapshot> findBySessionIdOrderByTimestampDesc(Long sessionId);

    /**
     * Finds the most recent snapshot for a session.
     */
    Optional<CrowdSnapshot> findFirstBySessionIdOrderByTimestampDesc(Long sessionId);

    /**
     * Finds snapshot at a specific spin sequence.
     */
    Optional<CrowdSnapshot> findBySessionIdAndSpinSequence(Long sessionId, Integer spinSequence);

    /**
     * Gets the last N snapshots for trend analysis.
     */
    @Query(value = "SELECT * FROM crowd_snapshots WHERE session_id = :sessionId ORDER BY timestamp DESC LIMIT :limit", nativeQuery = true)
    List<CrowdSnapshot> findLastNSnapshots(@Param("sessionId") Long sessionId, @Param("limit") int limit);

    /**
     * Counts snapshots for a session.
     */
    Long countBySessionId(Long sessionId);
}
