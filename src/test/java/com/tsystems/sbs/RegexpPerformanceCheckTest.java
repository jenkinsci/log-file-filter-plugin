package com.tsystems.sbs;

import hudson.util.FormValidation;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegexpPerformanceCheckTest {

    @Test
    void acceptsLiteralAndLinearPatterns() {
        for (String regexp : new String[] {"PASSWORD=\\S+", "Authorization:\\s*Basic\\s+\\S+", "a", ""}) {
            assertEquals(FormValidation.Kind.OK, RegexpPerformanceCheck.check(Pattern.compile(regexp)).kind, regexp);
        }
    }

    @Test
    void warnsAboutQuadraticPatternWithoutLeavingMatcherRunning() {
        FormValidation result = assertTimeoutPreemptively(Duration.ofSeconds(5),
                () -> RegexpPerformanceCheck.check(Pattern.compile("(\\S*)PASSWORD=\\S*")));

        assertEquals(FormValidation.Kind.WARNING, result.kind);
        assertTrue(result.getMessage().contains("100 ms"));
        assertTrue(result.getMessage().contains("still save"));
    }

    @Test
    void checksRepeatedMatchesRatherThanOnlyTheFirst() {
        assertEquals(FormValidation.Kind.WARNING,
                RegexpPerformanceCheck.check(Pattern.compile("\\Aa|a+Z")).kind);
    }

    @Test
    void warnsAboutRepeatedPrefixesAndNearMisses() {
        for (String regexp : new String[] {"AWS_[a-zA-Z_]+=\\S+", "(?i)dd.*KEY", "^(a+)+$", "\\d+Z", "\\s+Z"}) {
            assertEquals(FormValidation.Kind.WARNING, RegexpPerformanceCheck.check(Pattern.compile(regexp)).kind, regexp);
        }
    }

    @Test
    void warnsWhenTimeBudgetIsExhausted() {
        assertEquals(FormValidation.Kind.WARNING,
                RegexpPerformanceCheck.check(Pattern.compile("PASSWORD=\\S+"), 0).kind);
    }
}
