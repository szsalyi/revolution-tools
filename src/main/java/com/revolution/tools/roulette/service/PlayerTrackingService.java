package com.revolution.tools.roulette.service;

import com.revolution.tools.roulette.dto.request.BatchRecordPlayerWinsRequest;
import com.revolution.tools.roulette.dto.request.RecordPlayerWinRequest;
import com.revolution.tools.roulette.dto.response.TrackedPlayerResponse;
import com.revolution.tools.roulette.entity.TrackedPlayer;

import java.util.List;

/**
 * Service for tracking visible players from Evolution UI.
 * Records player wins, identifies high rollers, and maintains player statistics.
 */
public interface PlayerTrackingService {

    /**
     * Record a single player win observed in the UI.
     *
     * @param sessionId Session identifier
     * @param request Player win details
     * @return Updated player information
     */
    TrackedPlayerResponse recordPlayerWin(Long sessionId, RecordPlayerWinRequest request);

    /**
     * Record multiple player wins from the same spin.
     *
     * @param sessionId Session identifier
     * @param request Batch of winners
     * @return List of updated player information
     */
    List<TrackedPlayerResponse> recordBatchPlayerWins(Long sessionId, BatchRecordPlayerWinsRequest request);

    /**
     * Get all tracked players for a session.
     *
     * @param sessionId Session identifier
     * @return List of tracked players
     */
    List<TrackedPlayerResponse> getTrackedPlayers(Long sessionId);

    /**
     * Get high rollers for a session.
     *
     * @param sessionId Session identifier
     * @return List of high roller players
     */
    List<TrackedPlayerResponse> getHighRollers(Long sessionId);

    /**
     * Get a specific tracked player by identifier.
     *
     * @param sessionId Session identifier
     * @param playerIdentifier Player name/identifier
     * @return Player information or null if not found
     */
    TrackedPlayerResponse getPlayer(Long sessionId, String playerIdentifier);

    /**
     * Get players who have been active recently.
     *
     * @param sessionId Session identifier
     * @param lookbackSpins Number of spins to look back
     * @return List of recently active players
     */
    List<TrackedPlayerResponse> getRecentlyActivePlayers(Long sessionId, int lookbackSpins);

    /**
     * Update high roller classifications for all players in session.
     *
     * @param sessionId Session identifier
     */
    void updateHighRollerClassifications(Long sessionId);

    /**
     * Get the count of unique players tracked.
     *
     * @param sessionId Session identifier
     * @return Number of unique players
     */
    int getUniquePlayerCount(Long sessionId);

    /**
     * Get the count of high rollers.
     *
     * @param sessionId Session identifier
     * @return Number of high rollers
     */
    int getHighRollerCount(Long sessionId);

    /**
     * Internal method to get entity for service-to-service communication.
     */
    TrackedPlayer getTrackedPlayerEntity(Long sessionId, String playerIdentifier);
}
