package com.tsystems.sbs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class RegexpPerformanceTest {

    private static final int INPUT_LENGTH = 50_000;
    private static final Duration MAX_EXECUTION_TIME = Duration.ofSeconds(1);

    static List<RegexpPair> regexpPairs() {
        List<RegexpPair> pairs = new ArrayList<>();
        pairs.addAll(DefaultRegexpPairs.getDefaultRegexes());
        pairs.addAll(DefaultRegexpPairs.getDefaultRegexesAWS());
        pairs.addAll(DefaultRegexpPairs.getDefaultRegexesDD());
        pairs.add(new RegexpPair("PASSWORD=\\S++", "PASSWORD=********"));
        pairs.add(new RegexpPair("(Authorization:\\s* \\[?Basic\\s*)\\S*\\]?", "$1********"));
        // Add custom RegexpPair entries here to include them in the timing check.
        return pairs;
    }

    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("regexpPairs")
    void testLongInputWithoutWhitespace(RegexpPair pair) {
        for (String prefix : List.of(
                "", "https://", "https://user:", "https://user:password@",
                "AWS_ACCESS_KEY_ID=", "aws_secret_access_key=", "\"SessionToken\":\"", "datadog=", "dd=", "dogapi=", "Authorization: ",
                "Authorization: Basic ", "Authorization: [Basic ")) {
            String input = prefix + "a".repeat(INPUT_LENGTH - prefix.length());

            checkPerformance(pair, input, prefix);
        }
    }

    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("regexpPairs")
    void repeatedPrefixesWithoutCredentials(RegexpPair pair) {
        for (String prefix : List.of("AWS_", "aws_", "\"AccessKeyId\": ", "added ", "DD=", "dogapi ")) {
            checkPerformance(pair, prefix.repeat(INPUT_LENGTH / prefix.length()), prefix);
        }
    }

    @Test
    void longJsonEscapeRunsWithAndWithoutClosingQuotes() {
        String prefix = "\"Token\":\"";
        String unfinished = prefix + "\\\"".repeat(INPUT_LENGTH / 2);
        for (RegexpPair pair : DefaultRegexpPairs.getDefaultRegexesAWS()) {
            checkPerformance(pair, unfinished, prefix);
            checkPerformance(pair, unfinished + "\"", prefix);
        }
    }

    private static void checkPerformance(RegexpPair pair, String input, String prefix) {
        assertTimeoutPreemptively(MAX_EXECUTION_TIME, () -> pair.replaceMatches(input),
                () -> "Pattern " + pair.getRegexp() + " exceeded " + MAX_EXECUTION_TIME
                        + " on " + input.length() + " characters with prefix '" + prefix + "'");
    }
}
