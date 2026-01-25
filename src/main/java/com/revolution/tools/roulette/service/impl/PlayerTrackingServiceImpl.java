package com.revolution.tools.roulette.service.impl;

import com.revolution.tools.roulette.dto.request.BatchRecordPlayerWinsRequest;
import com.revolution.tools.roulette.dto.request.RecordPlayerWinRequest;
import com.revolution.tools.roulette.dto.response.TrackedPlayerResponse;
import com.revolution.tools.roulette.entity.PlayerWinRecord;
import com.revolution.tools.roulette.entity.TrackedPlayer;
import com.revolution.tools.roulette.repository.PlayerWinRecordRepository;
import com.revolution.tools.roulette.repository.TrackedPlayerRepository;
import com.revolution.tools.roulette.service.PlayerTrackingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Implementation of PlayerTrackingService for tracking visible players.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlayerTrackingServiceImpl implements PlayerTrackingService {

    private final TrackedPlayerRepository playerRepository;
    private final PlayerWinRecordRepository winRecordRepository;

    @Override
    @Transactional
    public TrackedPlayerResponse recordPlayerWin(Long sessionId, RecordPlayerWinRequest request) {
        log.info("Recording player win: session={}, player={}, number={}, amount={}",
                sessionId, request.getPlayerName(), request.getWinningNumber(), request.getAmountWon());

        // Find or create player
        TrackedPlayer player = playerRepository
                .findBySessionIdAndPlayerIdentifier(sessionId, request.getPlayerName())
                .orElseGet(() -> createNewPlayer(sessionId, request.getPlayerName()));

        // Record the win
        player.recordWin(request.getWinningNumber(), request.getAmountWon());
        player = playerRepository.save(player);

        // Create win record
        Integer sequence = winRecordRepository.getLatestSequence(sessionId);
        sequence = (sequence == null) ? 1 : sequence + 1;

        PlayerWinRecord winRecord = PlayerWinRecord.builder()
                .playerId(player.getId())
                .sessionId(sessionId)
                .spinId(request.getSpinId())
                .winningNumber(request.getWinningNumber())
                .amountWon(request.getAmountWon())
                .sequenceInSession(sequence)
                .timestamp(LocalDateTime.now())
                .build();

        winRecordRepository.save(winRecord);

        log.info("Player {} now has {} total wins", request.getPlayerName(), player.getTotalWinsObserved());

        return mapToResponse(player);
    }

    @Override
    @Transactional
    public List<TrackedPlayerResponse> recordBatchPlayerWins(Long sessionId, BatchRecordPlayerWinsRequest request) {
        log.info("Recording batch player wins: session={}, number={}, winners={}",
                sessionId, request.getWinningNumber(), request.getWinners().size());

        List<TrackedPlayerResponse> responses = new ArrayList<>();

        for (BatchRecordPlayerWinsRequest.WinnerEntry winner : request.getWinners()) {
            RecordPlayerWinRequest singleRequest = RecordPlayerWinRequest.builder()
                    .playerName(winner.getPlayerName())
                    .winningNumber(request.getWinningNumber())
                    .amountWon(winner.getAmountWon())
                    .spinId(request.getSpinId())
                    .build();

            responses.add(recordPlayerWin(sessionId, singleRequest));
        }

        return responses;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrackedPlayerResponse> getTrackedPlayers(Long sessionId) {
        return playerRepository.findBySessionIdOrderByLastSeenAtDesc(sessionId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrackedPlayerResponse> getHighRollers(Long sessionId) {
        return playerRepository.findBySessionIdAndIsHighRollerTrueOrderByTotalAmountWonDesc(sessionId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public TrackedPlayerResponse getPlayer(Long sessionId, String playerIdentifier) {
        return playerRepository.findBySessionIdAndPlayerIdentifier(sessionId, playerIdentifier)
                .map(this::mapToResponse)
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrackedPlayerResponse> getRecentlyActivePlayers(Long sessionId, int lookbackSpins) {
        return playerRepository.findRecentlyActivePlayersInSession(sessionId, lookbackSpins)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void updateHighRollerClassifications(Long sessionId) {
        log.debug("Updating high roller classifications for session {}", sessionId);

        BigDecimal medianWin = playerRepository.getAverageWinAmountForSession(sessionId);
        if (medianWin == null) {
            medianWin = BigDecimal.ZERO;
        }

        List<TrackedPlayer> players = playerRepository.findBySessionIdOrderByLastSeenAtDesc(sessionId);
        for (TrackedPlayer player : players) {
            player.evaluateHighRollerStatus(medianWin);
            playerRepository.save(player);
        }

        long highRollerCount = players.stream().filter(TrackedPlayer::getIsHighRoller).count();
        log.info("Updated classifications: {} high rollers out of {} players", highRollerCount, players.size());
    }

    @Override
    @Transactional(readOnly = true)
    public int getUniquePlayerCount(Long sessionId) {
        Long count = playerRepository.countBySessionId(sessionId);
        return count != null ? count.intValue() : 0;
    }

    @Override
    @Transactional(readOnly = true)
    public int getHighRollerCount(Long sessionId) {
        Long count = playerRepository.countBySessionIdAndIsHighRollerTrue(sessionId);
        return count != null ? count.intValue() : 0;
    }

    @Override
    @Transactional(readOnly = true)
    public TrackedPlayer getTrackedPlayerEntity(Long sessionId, String playerIdentifier) {
        return playerRepository.findBySessionIdAndPlayerIdentifier(sessionId, playerIdentifier)
                .orElse(null);
    }

    private TrackedPlayer createNewPlayer(Long sessionId, String playerIdentifier) {
        log.info("Creating new tracked player: {}", playerIdentifier);

        return TrackedPlayer.builder()
                .sessionId(sessionId)
                .playerIdentifier(playerIdentifier)
                .firstSeenAt(LocalDateTime.now())
                .lastSeenAt(LocalDateTime.now())
                .totalWinsObserved(0)
                .totalAmountWon(BigDecimal.ZERO)
                .isHighRoller(false)
                .build();
    }

    private TrackedPlayerResponse mapToResponse(TrackedPlayer player) {
        List<Integer> favoriteNums = null;
        if (player.getFavoriteNumbers() != null && !player.getFavoriteNumbers().isEmpty()) {
            favoriteNums = Arrays.stream(player.getFavoriteNumbers().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(Integer::parseInt)
                    .collect(Collectors.toList());
        }

        List<String> favoriteSects = null;
        if (player.getFavoriteSections() != null && !player.getFavoriteSections().isEmpty()) {
            favoriteSects = Arrays.asList(player.getFavoriteSections().split(","));
        }

        return TrackedPlayerResponse.builder()
                .id(player.getId())
                .playerIdentifier(player.getPlayerIdentifier())
                .totalWinsObserved(player.getTotalWinsObserved())
                .totalAmountWon(player.getTotalAmountWon())
                .averageWinAmount(player.getAverageWinAmount())
                .largestWin(player.getLargestWin())
                .isHighRoller(player.getIsHighRoller())
                .highRollerConfidence(player.getHighRollerConfidence())
                .favoriteNumbers(favoriteNums)
                .favoriteSections(favoriteSects)
                .firstSeenAt(player.getFirstSeenAt())
                .lastSeenAt(player.getLastSeenAt())
                .build();
    }
}
