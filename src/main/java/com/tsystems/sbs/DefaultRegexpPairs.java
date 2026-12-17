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
            new RegexpPair("password=\\S*", "password=********") // PASSWORD MASKING
    );

    private static final List<RegexpPair> DEFAULT_REGEXES_AWS = List.of(
            new RegexpPair("(AWS_[a-zA-Z_]+=)(\\S+)", "$1********"), // AWS RegExp MASKING
            new RegexpPair("(aws_[a-zA-Z_]+=)(\\S+)", "$1********")
    );

    private static final List<RegexpPair> DEFAULT_REGEXES_DD = List.of(
            new RegexpPair("((?i)(\\bdatadog|dd|dogapi\\b).*)(\\b([a-zA-Z-0-9]{32})\\b)", "$1********"), // Datadog RegExp MASKING API KEY
            new RegexpPair("((?i)(\\bdatadog|dd|dogapi\\b).*)(\\b([a-zA-Z-0-9]{40})\\b)", "$1********") // Datadog RegExp MASKING APP KEY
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
