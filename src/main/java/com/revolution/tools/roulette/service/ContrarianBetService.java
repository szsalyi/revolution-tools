package com.revolution.tools.roulette.service;

import com.revolution.tools.roulette.dto.response.ContrarianSuggestionResponse;
import com.revolution.tools.roulette.enums.BetStrategy;

import java.math.BigDecimal;
import java.util.List;

/**
 * Service for generating contrarian bet suggestions based on crowd analysis.
 * Implements the theory that betting against the crowd may be profitable
 * if the game system optimizes against player bet concentrations.
 */
public interface ContrarianBetService {

    /**
     * Generate contrarian bet suggestions using default strategy.
     *
     * @param sessionId Session identifier
     * @return Contrarian suggestions with bet items
     */
    ContrarianSuggestionResponse generateContrarianBets(Long sessionId);

    /**
     * Generate contrarian bet suggestions with specific strategy.
     *
     * @param sessionId Session identifier
     * @param strategy Betting strategy to apply
     * @return Contrarian suggestions with bet items
     */
    ContrarianSuggestionResponse generateContrarianBets(Long sessionId, BetStrategy strategy);

    /**
     * Generate contrarian bet suggestions with custom bankroll allocation.
     *
     * @param sessionId Session identifier
     * @param strategy Betting strategy
     * @param bankrollPercent Percentage of bankroll to stake
     * @return Contrarian suggestions with bet items
     */
    ContrarianSuggestionResponse generateContrarianBets(Long sessionId, BetStrategy strategy, BigDecimal bankrollPercent);

    /**
     * Get numbers that specifically fade high roller positions.
     *
     * @param sessionId Session identifier
     * @return Fade suggestions for high roller positions
     */
    ContrarianSuggestionResponse fadeHighRollers(Long sessionId);

    /**
     * Get numbers that follow high roller positions.
     * Alternative strategy for users who believe high rollers have edge.
     *
     * @param sessionId Session identifier
     * @return Follow suggestions for high roller positions
     */
    ContrarianSuggestionResponse followHighRollers(Long sessionId);

    /**
     * Get pure contrarian numbers (most neglected by crowd).
     *
     * @param sessionId Session identifier
     * @param maxNumbers Maximum numbers to suggest
     * @return List of contrarian numbers
     */
    List<Integer> getPureContrarianNumbers(Long sessionId, int maxNumbers);

    /**
     * Get sections that are underbet by the crowd.
     *
     * @param sessionId Session identifier
     * @return List of neglected section names
     */
    List<String> getNeglectedSections(Long sessionId);

    /**
     * Calculate optimal stake distribution for contrarian bets.
     *
     * @param sessionId Session identifier
     * @param totalStake Total amount to stake
     * @param numbers Numbers to bet on
     * @return Stake per number
     */
    BigDecimal calculateStakePerNumber(Long sessionId, BigDecimal totalStake, List<Integer> numbers);

    /**
     * Check if contrarian strategy is viable (enough crowd data).
     *
     * @param sessionId Session identifier
     * @return true if contrarian betting is recommended
     */
    boolean isContrarianViable(Long sessionId);
}
