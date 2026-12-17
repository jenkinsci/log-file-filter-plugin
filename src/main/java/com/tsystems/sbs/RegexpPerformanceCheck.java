package com.tsystems.sbs;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.util.FormValidation;

import java.io.Serial;
import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class RegexpPerformanceCheck {

    static final int INPUT_LENGTH = 50_000;
    private static final long TIME_LIMIT_NANOS = Duration.ofMillis(100).toNanos();
    private static final List<String> TEST_LINES = Stream.concat(
            Stream.of(
                    "", "https://", "https://user:", "https://user:password@",
                    "AWS_ACCESS_KEY_ID=", "aws_secret_access_key=", "datadog=", "dd=", "dogapi=",
                    "PASSWORD=", "Authorization: ", "Authorization: Basic ", "Authorization: [Basic ")
                    .map(prefix -> prefix + "a".repeat(INPUT_LENGTH - prefix.length())),
            // Repeated starts without a terminator, plus long runs that fail at the last character.
            Stream.of("AWS_", "aws_", "added ", "a", "1", " ")
                    .map(unit -> unit.repeat(INPUT_LENGTH / unit.length() + 1).substring(0, INPUT_LENGTH - 1) + "!"))
            .toList();

    private RegexpPerformanceCheck() {
    }

    static FormValidation check(Pattern pattern) {
        return check(pattern, TIME_LIMIT_NANOS);
    }

    static FormValidation check(Pattern pattern, long timeLimitNanos) {
        for (String line : TEST_LINES) {
            TimedCharSequence input = new TimedCharSequence(line, System.nanoTime() + timeLimitNanos);
            try {
                Matcher matcher = pattern.matcher(input);
                while (matcher.find()) {
                    input.checkDeadline();
                }
                input.checkDeadline();
            } catch (MatchTimeoutException e) {
                return FormValidation.warning(
                        "This regular expression exceeded 100 ms on a 50,000-character test line. "
                                + "It may significantly slow down build logging. You can still save it.");
            } catch (StackOverflowError e) {
                return FormValidation.warning(
                        "This regular expression exhausted the stack on a 50,000-character test line. "
                                + "It may fail during build logging. You can still save it.");
            }
        }
        return FormValidation.ok();
    }

    private static final class TimedCharSequence implements CharSequence {
        private final String value;
        private final long deadline;

        private TimedCharSequence(String value, long deadline) {
            this.value = value;
            this.deadline = deadline;
        }

        private void checkDeadline() {
            if (System.nanoTime() - deadline >= 0) {
                throw new MatchTimeoutException();
            }
        }

        @Override
        public int length() {
            return value.length();
        }

        @Override
        public char charAt(int index) {
            // Java regex matching ignores thread interruption; abort at input access instead.
            checkDeadline();
            return value.charAt(index);
        }

        @Override
        public @NonNull CharSequence subSequence(int start, int end) {
            checkDeadline();
            return new TimedCharSequence(value.substring(start, end), deadline);
        }

        @Override
        public @NonNull String toString() {
            checkDeadline();
            return value;
        }
    }

    private static final class MatchTimeoutException extends RuntimeException {
        @Serial
        private static final long serialVersionUID = 1L;
    }
}
