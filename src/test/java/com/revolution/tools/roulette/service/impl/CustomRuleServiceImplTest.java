package com.revolution.tools.roulette.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.revolution.tools.roulette.dto.response.MatchedRule;
import com.revolution.tools.roulette.entity.CustomRule;
import com.revolution.tools.roulette.entity.RouletteSpin;
import com.revolution.tools.roulette.enums.RuleType;
import com.revolution.tools.roulette.repository.CustomRuleRepository;
import com.revolution.tools.roulette.repository.RouletteSpinRepository;
import com.revolution.tools.roulette.service.PatternAnalyzerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * Tests for the configJson-driven settings of TIME_BASED and GAP_PATTERN rules.
 */
class CustomRuleServiceImplTest {

    private static final Long SESSION_ID = 1L;

    private CustomRuleRepository ruleRepository;
    private RouletteSpinRepository spinRepository;
    private CustomRuleServiceImpl service;

    @BeforeEach
    void setUp() {
        ruleRepository = Mockito.mock(CustomRuleRepository.class);
        spinRepository = Mockito.mock(RouletteSpinRepository.class);
        service = new CustomRuleServiceImpl(
                ruleRepository,
                spinRepository,
                Mockito.mock(PatternAnalyzerService.class),
                new ObjectMapper());
    }

    @Test
    void timeBasedRuleUsesSpinThresholdFromConfig() {
        givenSpins(10);
        givenRule(timeBasedRule("{\"spinThreshold\": 10}"));

        assertThat(evaluate()).hasSize(1);
    }

    @Test
    void timeBasedRuleDoesNotMatchBelowConfiguredThreshold() {
        givenSpins(9);
        givenRule(timeBasedRule("{\"spinThreshold\": 10}"));

        assertThat(evaluate()).isEmpty();
    }

    @Test
    void timeBasedRuleFallsBackToDefaultThresholdWithoutConfig() {
        givenSpins(49);
        givenRule(timeBasedRule(null));

        assertThat(evaluate()).isEmpty();

        givenSpins(50);
        assertThat(evaluate()).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "{}", "{\"spinThreshold\": 0}", "{\"spinThreshold\": -5}",
            "{\"spinThreshold\": \"many\"}", "{\"spinThreshold\": null}"})
    void timeBasedRuleFallsBackToDefaultThresholdForUnusableConfig(String configJson) {
        givenSpins(49);
        givenRule(timeBasedRule(configJson));

        assertThat(evaluate()).isEmpty();
    }

    @Test
    void gapPatternRuleUsesGapSizeFromConfig() {
        // 5 spins: the two oldest (1, 2) never repeat inside a 3-spin gap window
        givenSpins(List.of(7, 8, 9, 2, 1));
        givenRule(gapPatternRule("{\"gapSize\": 3}"));

        List<MatchedRule> matched = evaluate();

        assertThat(matched).hasSize(1);
        assertThat(matched.get(0).getTriggerNumbers()).containsExactly(2, 1);
        assertThat(matched.get(0).getReason()).contains("last 3 spins");
    }

    @Test
    void gapPatternRuleFallsBackToDefaultGapSizeForUnusableConfig() {
        // Fewer than the default gap size (20) + 1 spins, so the rule cannot match
        givenSpins(15);
        givenRule(gapPatternRule("{\"gapSize\": \"wide\"}"));

        assertThat(evaluate()).isEmpty();
    }

    private List<MatchedRule> evaluate() {
        return service.evaluateRules(SESSION_ID, 100);
    }

    private void givenRule(CustomRule rule) {
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(rule));
    }

    /**
     * Stub {@code count} distinct spins, most recent first.
     */
    private void givenSpins(int count) {
        givenSpins(IntStream.rangeClosed(1, count).boxed().toList());
    }

    private void givenSpins(List<Integer> numbers) {
        List<RouletteSpin> spins = numbers.stream()
                .map(number -> RouletteSpin.builder().sessionId(SESSION_ID).spinNumber(number).build())
                .toList();
        when(spinRepository.findLastNSpins(anyLong(), anyInt())).thenReturn(spins);
    }

    private CustomRule timeBasedRule(String configJson) {
        return CustomRule.builder()
                .id(1L)
                .name("Time based")
                .ruleType(RuleType.TIME_BASED)
                .triggerNumbers("")
                .suggestedNumbers("5,10")
                .configJson(configJson)
                .build();
    }

    private CustomRule gapPatternRule(String configJson) {
        return CustomRule.builder()
                .id(2L)
                .name("Gap pattern")
                .ruleType(RuleType.GAP_PATTERN)
                .triggerNumbers("")
                .suggestedNumbers("")
                .configJson(configJson)
                .build();
    }
}
