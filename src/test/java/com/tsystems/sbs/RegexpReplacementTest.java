package com.tsystems.sbs;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RegexpReplacementTest {
    private static String filter(String input, List<RegexpPair> pairs) {
        for (RegexpPair pair : pairs) {
            String result = pair.replaceMatches(input);
            if (result != null) {
                input = result;
            }
        }
        return input;
    }

    // AWS and Ansible examples from PR #93.
    private static final String ACCESS_KEY = "ASIAU5QBETVVXEXAMPLE";
    private static final String SECRET = "/lD8T9bXuZUW/F/8MutOB1vDXK2uG/gNHUe/d8bG";
    private static final String TOKEN = "Z1XKqTnKIHd7eLJhBZb9QWVcG0Rj3f8z1uYgO4Xm6vNiD5F7cM9pA";

    @Test
    void masksAnsibleInstanceProfileJsonWithoutChangingFieldNames() {
        String line = """
                log message with json {"ansible_ec2_iam_security_credentials_instance_profiles_accesskeyid": "%s",\
                "ansible_ec2_iam_security_credentials_instance_profiles_secretaccesskey": "%s",\
                "ansible_ec2_iam_security_credentials_instance_profiles_token":"%s"}""";
        assertEquals(line.formatted("********", "********", "********"),
                filter(line.formatted(ACCESS_KEY, SECRET, TOKEN), DefaultRegexpPairs.getDefaultRegexesAWS()));
    }

    @Test
    void masksEscapedAwsJsonWithoutChangingQuotesOrSpacing() {
        String line = """
                log message with escaped json {\\"AccessKeyId\\" : \\"%s\\", \\"SecretAccessKey\\" : \\"%s\\",\\"Token\\" : \\"%s\\"}""";
        assertEquals(line.formatted("********", "********", "********"),
                filter(line.formatted(ACCESS_KEY, SECRET, TOKEN), DefaultRegexpPairs.getDefaultRegexesAWS()));
    }

    @Test
    void masksAssumeRoleCredentialsAlongsideShellAssignments() {
        String line = """
                AWS_KEY=example {"Credentials":{"AccessKeyId":"%s","SecretAccessKey":"%s","SessionToken":"%s",\
                "Expiration":"2026-01-01T00:00:00Z"}}""";
        assertEquals(line.replace("AWS_KEY=example", "AWS_KEY=********").formatted("********", "********", "********"),
                filter(line.formatted(ACCESS_KEY, SECRET, TOKEN), DefaultRegexpPairs.getDefaultRegexesAWS()));
    }

    @Test
    void masksJsonValuesBeforeAwsAssignmentsConsumeTheirNames() {
        for (String prefix : List.of("AWS_CREDENTIALS=", "aws_credentials=")) {
            for (String quote : List.of("\"", "\\\"")) {
                String input = prefix + "{\"SecretAccessKey\": \"secret\", \"SessionToken\": \"token\"}";
                String expected = prefix + "******** \"********\", \"SessionToken\": \"********\"}";
                assertEquals(expected.replace("\"", quote),
                        filter(input.replace("\"", quote), DefaultRegexpPairs.getDefaultRegexesAWS()));
            }
        }
    }

    @Test
    void masksEscapedQuotesAndBackslashesWithoutSwallowingAdjacentFields() {
        String expected = "{\"Token\":\"********\",\"keep\":\"visible\",\"SessionToken\":\"********\"}";
        for (String value : List.of("abc\\\"def", "\\\"", "abc\\\\", "abc\\\\\\\"def", "a\\nb\\/c")) {
            String input = "{\"Token\":\"" + value + "\",\"keep\":\"visible\",\"SessionToken\":\"next\"}";
            assertEquals(expected, filter(input, DefaultRegexpPairs.getDefaultRegexesAWS()));
            assertEquals(escapeJson(expected), filter(escapeJson(input), DefaultRegexpPairs.getDefaultRegexesAWS()));
        }
    }

    private static String escapeJson(String json) {
        return json.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    @Test
    void skipsUnrelatedEmptyAndIncompleteJsonFields() {
        for (String line : List.of(
                "{\"NextToken\":\"page\",\"pagination_token\":\"page\",\"Token\":null}",
                "{\"Token\":\"\"}", "{\\\"Token\\\":\\\"\\\"}", "{\"AccessKeyId\":\"unfinished")) {
            assertEquals(line, filter(line, DefaultRegexpPairs.getDefaultRegexesAWS()));
        }
    }

    @Test
    void masksAwsShellAssignmentsAndPreservesCommand() {
        String input = "+ AWS_ACCESS_KEY_ID=AKIAIOSFODNN7EXAMPLE AWS_SECRET_ACCESS_KEY=example/key+1 "
                + "AWS_SESSION_TOKEN=example== aws s3 ls";
        assertEquals("+ AWS_ACCESS_KEY_ID=******** AWS_SECRET_ACCESS_KEY=******** "
                + "AWS_SESSION_TOKEN=******** aws s3 ls", filter(input, DefaultRegexpPairs.getDefaultRegexesAWS()));
        assertEquals("aws_secret_access_key=********", filter("aws_secret_access_key=example/key+1",
                DefaultRegexpPairs.getDefaultRegexesAWS()));
    }

    @Test
    void preservesTrailingAwsPrefixWhenItIsPartOfTheName() {
        assertEquals("AWS_AWS_=******** aws_aws_=******** Aws_KEY=value",
                filter("AWS_AWS_=one aws_aws_=two Aws_KEY=value", DefaultRegexpPairs.getDefaultRegexesAWS()));
    }

    @Test
    void masksDatadogHeadersInCurlCommand() {
        String command = "+ curl -sS https://api.datadoghq.eu/api/v1/monitor ";
        String headers = "-H 'DD-API-KEY: " + "a".repeat(32) + "' -H 'DD-APPLICATION-KEY: " + "b".repeat(40) + "'";
        assertEquals(command + "-H 'DD-API-KEY: ********' -H 'DD-APPLICATION-KEY: ********'",
                filter(command + headers, DefaultRegexpPairs.getDefaultRegexesDD()));
    }

    @Test
    void preservesDatadogMarkerBoundaries() {
        String key = "a".repeat(32);
        String unmarked = "build mydatadog dogapiClient " + key;
        assertEquals(unmarked, filter(unmarked, DefaultRegexpPairs.getDefaultRegexesDD()));
    }

    @Test
    void masksWholeHyphenatedApplicationKeysBeforeShorterApiKeys() {
        String api = "a".repeat(32);
        for (String app : List.of("1234567-" + api, api + "-1234567")) {
            assertEquals("DD ********", filter("DD " + app, DefaultRegexpPairs.getDefaultRegexesDD()));
            assertEquals("DD ******** ******** ********",
                    filter("DD " + api + " " + app + " " + api, DefaultRegexpPairs.getDefaultRegexesDD()));
        }
    }

    @Test
    void skipsOrdinaryBuildOutput() {
        String line = "INFO [main] com.example.build.Runner - Finished stage 'compile' in 15.9s (exit code 0)";
        for (var pairs : List.of(DefaultRegexpPairs.getDefaultRegexesAWS(), DefaultRegexpPairs.getDefaultRegexesDD())) {
            for (RegexpPair pair : pairs) {
                assertNull(pair.replaceMatches(line));
            }
        }
    }

    @Test
    void preservesEmbeddedAndRepeatedAwsPrefixes() {
        String names = "AWS_".repeat(5000);
        String input = "pre" + names + "KEY=secret aws_aws_name=value AWS_=x AWS_KEY= AWS_2=no";
        assertEquals("pre" + names + "KEY=******** aws_aws_name=******** AWS_=x AWS_KEY= AWS_2=no",
                filter(input, DefaultRegexpPairs.getDefaultRegexesAWS()));
    }

    @Test
    void masksEveryDatadogKeyOfEachLengthPerLine() {
        String markers = "added ".repeat(5000);
        String api = "a".repeat(32);
        String app = "b".repeat(40);
        String input = markers + api + ", " + app + " / " + api + " " + app + "\r\n" + api + "\nDOGAPI " + app;
        assertEquals(markers + "********, ******** / ******** ********\r\n" + api + "\nDOGAPI ********",
                filter(input, DefaultRegexpPairs.getDefaultRegexesDD()));
    }

    @Test
    void datadogContinuationPreservesTextAndStopsAtLineBreaks() {
        String key = "a".repeat(32);
        String input = "prefix DaTaDoG: " + key + " / next=" + key + "\r" + key + "\rDD " + key;
        assertEquals("prefix DaTaDoG: ******** / next=********\r" + key + "\rDD ********",
                filter(input, DefaultRegexpPairs.getDefaultRegexesDD()));
    }

    @Test
    void requiresDatadogMarkerAndExactKeyLength() {
        String key = "a".repeat(32);
        String prefix = key + " DD " + key + "a " + "b".repeat(39) + " ";
        assertEquals(prefix + "********", filter(prefix + key, DefaultRegexpPairs.getDefaultRegexesDD()));
        assertEquals(key, filter(key, DefaultRegexpPairs.getDefaultRegexesDD()));
    }

    @Test
    void masksEmptyAndNonemptyPasswordsWithoutConsumingWhitespace() {
        assertEquals("password=********\tpassword=******** end\r\n",
                filter("password=\tpassword=a=b end\r\n", DefaultRegexpPairs.getDefaultRegexes()));
    }

    @Test
    void handlesNoMatchAndZeroWidthCustomMatches() {
        RegexpPair pair = new RegexpPair("(?=(\\d))", "[$1]");
        assertNull(pair.replaceMatches("none"));
        assertEquals("a[1]1[2]2b", pair.replaceMatches("a12b"));
        assertEquals("same", new RegexpPair("same", "$0").replaceMatches("same"));
    }
}
