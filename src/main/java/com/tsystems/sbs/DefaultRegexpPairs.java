package com.tsystems.sbs;

import java.util.List;

/**
 * The default regexes (which use is activated by the checkbox 'Default regexp') are defined in this class.
 *
 * @author ccapdevi
 *
 */
public final class DefaultRegexpPairs {

    private static final List<RegexpPair> DEFAULT_REGEXES = List.of(
            new RegexpPair("(https?+://[^:\\s]++):[^@\\s]++@", "$1:********@"), // Passwd URL MASKING
            new RegexpPair("password=\\S*+", "password=********") // PASSWORD MASKING
    );

    // Group 2 is empty for plain JSON and a backslash for JSON inside a string.
    // An escaped quote or backslash starts with one backslash in plain JSON,
    // three when embedded. Consume escapes as units so a quote inside a value
    // cannot end the match. Possessive repetition keeps long escape runs iterative.
    private static final String JSON_TEXT = "[^\"\\\\\\r\\n]++";
    private static final String JSON_ESCAPE = "\\\\\\2(?:\\2[\"\\\\]|" + JSON_TEXT + ")";

    private static final List<RegexpPair> DEFAULT_REGEXES_AWS = List.of(
            // Mask JSON first, before an assignment like AWS_CREDENTIALS={"Token": "secret"}
            // consumes the field name and leaves its value behind.
            new RegexpPair("\"(?i)((?:ansible_ec2_iam_security_credentials_instance_profiles_)?"
                    + "(?:AccessKeyId|SecretAccessKey|SessionToken|Token)(\\\\?)\"[ \\t]*+:[ \\t]*+\\2\")"
                    + "(?:" + JSON_TEXT + "|" + JSON_ESCAPE + ")++\\2\"", "\"$1********$2\""),
            // Start at a literal prefix and stop at a later viable prefix to avoid rescanning long names.
            new RegexpPair("AWS_((?:(?!AWS_[a-zA-Z_])[a-zA-Z_])++=)\\S++", "AWS_$1********"),
            new RegexpPair("aws_((?:(?!aws_[a-zA-Z_])[a-zA-Z_])++=)\\S++", "aws_$1********")
    );

    // Jenkins normally supplies one line at a time. With (?m), ^ also lets each
    // embedded line start a fresh search. The dots never cross a line break.
    //
    // Group 1 preserves everything through the first marker. Consume the common
    // 'd' once before testing the case-insensitive alternatives. The lookbehind
    // checks the boundary before that 'd' only for datadog. As before, dd can
    // occur anywhere and dogapi requires a boundary only at the end.
    //
    // Keep the search anchored and atomic (?>...). Otherwise a line with many
    // occurrences of "dd" and no key can trigger a scan of the remaining text
    // for every marker, making the cost quadratic.
    //
    // After a key, \G resumes at the end of the last match. (?!\A) prevents
    // \G from bypassing the marker check at the start of the input. Group 1
    // is empty in the replacement on this path. Group 2 preserves the text
    // up to the nearest key, so $1$2 restores everything except the key.
    private static final String DATADOG_PREFIX =
            "(?im)(?:^((?>.*?d(?:d|ogapi\\b|(?<=\\bd)atadog)))|\\G(?!\\A))(.*?)";

    // Mask application keys first so a 32-character match cannot expose part of a hyphenated 40-character key.
    private static final List<RegexpPair> DEFAULT_REGEXES_DD = List.of(
            new RegexpPair(DATADOG_PREFIX + "\\b[a-zA-Z0-9-]{40}\\b", "$1$2********"),
            new RegexpPair(DATADOG_PREFIX + "\\b[a-zA-Z0-9-]{32}\\b", "$1$2********")
    );

    public static List<RegexpPair> getDefaultRegexes() {
        return DEFAULT_REGEXES;
    }

    public static List<RegexpPair> getDefaultRegexesAWS() {
        return DEFAULT_REGEXES_AWS;
    }

    public static List<RegexpPair> getDefaultRegexesDD() {
        return DEFAULT_REGEXES_DD;
    }
}
