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

    // Commit to the first marker per line, then find the nearest key. The
    // \G branch resumes after each key. Exclude the initial position (\A)
    // because \G also matches there before the first successful find().
    private static final List<RegexpPair> DEFAULT_REGEXES_DD = List.of(
            new RegexpPair("(?im)((?:^(?>.*?(?=d)(?:dd|dogapi\\b|\\bdatadog))|\\G(?!\\A)).*?)\\b[a-zA-Z0-9-]{32}\\b", "$1********"), // Datadog RegExp MASKING API KEY
            new RegexpPair("(?im)((?:^(?>.*?(?=d)(?:dd|dogapi\\b|\\bdatadog))|\\G(?!\\A)).*?)\\b[a-zA-Z0-9-]{40}\\b", "$1********") // Datadog RegExp MASKING APP KEY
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
