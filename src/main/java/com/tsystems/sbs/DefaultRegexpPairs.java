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

    // Start once per run of name characters. Commit to its first AWS_ prefix,
    // preserving any leading text so embedded names still get masked.
    private static final List<RegexpPair> DEFAULT_REGEXES_AWS = List.of(
            new RegexpPair("(?<![a-zA-Z_])((?>[a-zA-Z_]*?AWS_)[a-zA-Z_]++=)\\S++", "$1********"), // AWS RegExp MASKING
            new RegexpPair("(?<![a-zA-Z_])((?>[a-zA-Z_]*?aws_)[a-zA-Z_]++=)\\S++", "$1********")
    );

    // Commit to the first marker per line, then find the nearest key. The
    // \G branch resumes after each key. Exclude the initial position (\A)
    // because \G also matches there before the first successful find().
    private static final List<RegexpPair> DEFAULT_REGEXES_DD = List.of(
            new RegexpPair("(?im)((?:^(?>.*?(?:\\bdatadog|dd|dogapi\\b))|\\G(?!\\A)).*?)\\b[a-zA-Z0-9-]{32}\\b", "$1********"), // Datadog RegExp MASKING API KEY
            new RegexpPair("(?im)((?:^(?>.*?(?:\\bdatadog|dd|dogapi\\b))|\\G(?!\\A)).*?)\\b[a-zA-Z0-9-]{40}\\b", "$1********") // Datadog RegExp MASKING APP KEY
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
