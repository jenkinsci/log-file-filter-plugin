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
