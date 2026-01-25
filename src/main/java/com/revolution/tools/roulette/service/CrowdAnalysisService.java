package com.revolution.tools.roulette.service;

import com.revolution.tools.roulette.dto.response.CrowdAnalysisResponse;
import com.revolution.tools.roulette.entity.CrowdSnapshot;
import com.revolution.tools.roulette.enums.CrowdSentiment;
import com.revolution.tools.roulette.enums.RouletteSection;

import java.math.BigDecimal;
import java.util.List;

/**
 * Service for analyzing crowd betting patterns based on observed player wins.
 * Estimates where the "crowd" is betting and identifies contrarian opportunities.
 */
public interface CrowdAnalysisService {

    /**
     * Perform full crowd analysis for a session.
     *
     * @param sessionId Session identifier
     * @return Complete crowd analysis
     */
    CrowdAnalysisResponse analyzeCrowd(Long sessionId);

    /**
     * Perform crowd analysis with custom lookback window.
     *
     * @param sessionId Session identifier
     * @param lookbackSpins Number of spins to analyze
     * @return Crowd analysis
     */
    CrowdAnalysisResponse analyzeCrowd(Long sessionId, int lookbackSpins);

    /**
     * Estimate which numbers the crowd is betting on heavily.
     * Based on winner patterns - numbers with multiple different player wins.
     *
     * @param sessionId Session identifier
     * @param lookbackSpins Number of spins to analyze
     * @return List of estimated hot numbers
     */
    List<Integer> estimateCrowdHotNumbers(Long sessionId, int lookbackSpins);

    /**
     * Find numbers the crowd is likely ignoring.
     * Numbers with zero or minimal winner activity.
     *
     * @param sessionId Session identifier
     * @param lookbackSpins Number of spins to analyze
     * @return List of cold/neglected numbers
     */
    List<Integer> findNeglectedNumbers(Long sessionId, int lookbackSpins);

    /**
     * Estimate which sections the crowd is betting on.
     *
     * @param sessionId Session identifier
     * @return List of hot sections
     */
    List<RouletteSection> estimateCrowdSections(Long sessionId);

    /**
     * Calculate how concentrated the crowd's bets are.
     * Higher score = more concentrated = stronger contrarian signal.
     *
     * @param sessionId Session identifier
     * @return Concentration score (0.0 - 1.0)
     */
    BigDecimal calculateConcentrationScore(Long sessionId);

    /**
     * Determine the overall crowd sentiment.
     *
     * @param sessionId Session identifier
     * @return Crowd sentiment
     */
    CrowdSentiment determineSentiment(Long sessionId);

    /**
     * Save a snapshot of the current crowd analysis.
     *
     * @param sessionId Session identifier
     * @param spinSequence Current spin sequence number
     * @return Saved snapshot
     */
    CrowdSnapshot saveSnapshot(Long sessionId, int spinSequence);

    /**
     * Get historical snapshots for trend analysis.
     *
     * @param sessionId Session identifier
     * @param limit Max number of snapshots
     * @return List of historical snapshots
     */
    List<CrowdSnapshot> getHistoricalSnapshots(Long sessionId, int limit);

    /**
     * Check if there's enough data for reliable analysis.
     *
     * @param sessionId Session identifier
     * @return true if sufficient data exists
     */
    boolean hasSufficientData(Long sessionId);
}
