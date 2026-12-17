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

    // Keep the literal prefix first for fast searches. Stop at a later viable
    // prefix so repeated prefixes cannot cause rescans of the entire name.
    private static final List<RegexpPair> DEFAULT_REGEXES_AWS = List.of(
            new RegexpPair("AWS_((?:(?!AWS_[a-zA-Z_])[a-zA-Z_])++=)\\S++", "AWS_$1********"),
            new RegexpPair("aws_((?:(?!aws_[a-zA-Z_])[a-zA-Z_])++=)\\S++", "aws_$1********"),
            // Start at the key's opening quote. Group 2 keeps the same quote escaping
            // for plain JSON and JSON embedded in a string, including the closing quote.
            new RegexpPair("\"(?i)((?:ansible_ec2_iam_security_credentials_instance_profiles_)?"
                    + "(?:AccessKeyId|SecretAccessKey|SessionToken|Token)(\\\\?)\"[ \\t]*+:[ \\t]*+\\2\")"
                    + "(?!\\2\")[^\"\\r\\n]++\"", "\"$1********$2\"")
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

    // Match API keys first to preserve precedence when hyphenated keys overlap.
    private static final List<RegexpPair> DEFAULT_REGEXES_DD = List.of(
            new RegexpPair(DATADOG_PREFIX + "\\b[a-zA-Z0-9-]{32}\\b", "$1$2********"),
            new RegexpPair(DATADOG_PREFIX + "\\b[a-zA-Z0-9-]{40}\\b", "$1$2********")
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
