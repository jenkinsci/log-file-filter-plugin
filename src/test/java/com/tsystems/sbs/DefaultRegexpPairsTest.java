package com.tsystems.sbs;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DefaultRegexpPairsTest {
    @Test
    void masksUrlCredentialsAndRepeatedPasswords() {
        String line = "https://user:secret@example.org/path password=first password=second";
        assertEquals("https://user:********@example.org/path password=******** password=********", filter(line));
    }

    @Test
    void leavesOrdinaryUrlsAndOtherParametersAlone() {
        String line = "https://example.org:8080/path username=user passwordHint=example";
        assertEquals(line, filter(line));
    }

    private String filter(String line) {
        for (RegexpPair pair : DefaultRegexpPairs.getDefaultRegexes()) {
            line = pair.getCompiledRegexp().matcher(line).replaceAll(pair.getReplacement());
        }
        return line;
    }
}
