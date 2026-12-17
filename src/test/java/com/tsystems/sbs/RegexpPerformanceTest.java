package com.tsystems.sbs;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class RegexpPerformanceTest {

    private static final int INPUT_LENGTH = 50_000;
    private static final Duration MAX_EXECUTION_TIME = Duration.ofSeconds(100);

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
                "AWS_ACCESS_KEY_ID=", "aws_secret_access_key=", "datadog=", "dd=", "dogapi=", "Authorization: ",
                "Authorization: Basic ", "Authorization: [Basic ")) {
            String input = prefix + "a".repeat(INPUT_LENGTH - prefix.length());

            assertTimeoutPreemptively(MAX_EXECUTION_TIME, () -> {
                Matcher matcher = pair.getCompiledRegexp().matcher(input);
                if (matcher.find()) {
                    matcher.replaceAll(pair.getReplacement());
                }
            }, () -> "Pattern " + pair.getRegexp() + " exceeded " + MAX_EXECUTION_TIME
                    + " on " + INPUT_LENGTH + " characters with prefix '" + prefix + "'");
        }
    }
}
