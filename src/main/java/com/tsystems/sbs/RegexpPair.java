package com.tsystems.sbs;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.AbstractDescribableImpl;
import hudson.model.Descriptor;
import hudson.util.FormValidation;
import jenkins.model.Jenkins;
import org.kohsuke.stapler.DataBoundConstructor;
import org.kohsuke.stapler.DataBoundSetter;
import org.kohsuke.stapler.QueryParameter;
import org.kohsuke.stapler.interceptor.RequirePOST;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * This class represents a Regexp/Replacement pair. It also compiles internally the regexp into a Pattern object to
 * encourage that it is compiled only once to avoid performance issues.
 *
 * @author ccapdevi
 *
 */
public class RegexpPair extends AbstractDescribableImpl<RegexpPair> implements Serializable{

    @Serial
    private static final long serialVersionUID = -5445325528650992703L;
	private String regexp;
    private String replacement;
    private transient Pattern compiledRegexp;

    @Override
    public String toString() {
        return "RegexpPair{pattern=" + regexp + ", replacement=" + replacement + "}";
    }

    @DataBoundConstructor
    public RegexpPair(String regexp, String replacement) {
        this.regexp = regexp;
        this.replacement = replacement;
        this.compiledRegexp = Pattern.compile(this.regexp);
    }

    public String getRegexp() {
        return regexp;
    }

    @DataBoundSetter
    public void setRegexp(String regexp) {
        this.regexp = regexp;
        this.compiledRegexp = Pattern.compile(this.regexp);
    }

    public String getReplacement() {
        return replacement;
    }

    @DataBoundSetter
    public void setReplacement(String replacement) {
        this.replacement = replacement;
    }

    /** Returns null when there is no match, so the stream can keep the original bytes. */
    String replaceMatches(String line) {
        Matcher matcher = compiledRegexp.matcher(line);
        if (!matcher.find()) {
            return null;
        }
        StringBuilder result = new StringBuilder(line.length());
        do {
            matcher.appendReplacement(result, replacement);
        } while (matcher.find());
        return matcher.appendTail(result).toString();
    }

    public Pattern getCompiledRegexp() {
        return compiledRegexp;
    }

    @Serial
    protected Object readResolve() {
        this.compiledRegexp = Pattern.compile(Objects.requireNonNull(regexp, "Saved regexp pair is missing its pattern"));
        return this;
    }

    @Extension
    public static class DescriptorImpl extends Descriptor<RegexpPair> {
        @Override
        public @NonNull String getDisplayName() {
            return "Regular expression and replacement string pair.";
        }

        @RequirePOST
        @SuppressWarnings("unused") // Invoked by Stapler.
        public FormValidation doCheckRegexp(@QueryParameter String value) {
            Jenkins.get().checkPermission(Jenkins.ADMINISTER);
            if (value == null || value.isEmpty()) {
                return FormValidation.ok();
            }
            final Pattern pattern;
            try {
                pattern = Pattern.compile(value);
            } catch (PatternSyntaxException e) {
                return FormValidation.error("Invalid regular expression: " + e.getDescription());
            }
            return RegexpPerformanceCheck.check(pattern);
        }

        @RequirePOST
        @SuppressWarnings({"unused", "ResultOfMethodCallIgnored"}) // Stapler endpoint. The replacement result is discarded.
        public FormValidation doCheckReplacement(@QueryParameter String value, @QueryParameter String regexp) {
            Jenkins.get().checkPermission(Jenkins.ADMINISTER);
            if (value == null || value.isEmpty()) {
                return FormValidation.ok();
            }

            // The start anchor matches the empty input without evaluating the user's alternative.
            // The original alternative still defines all numbered and named groups.
            final Matcher matcher;
            try {
                matcher = Pattern.compile("\\A|" + Objects.toString(regexp, "")).matcher("");
            } catch (PatternSyntaxException e) {
                return FormValidation.ok(); // The regexp field shows the syntax error.
            }

            try {
                matcher.replaceFirst(value);
            } catch (IndexOutOfBoundsException e) {
                int count = matcher.groupCount();
                return FormValidation.error("%s. The regular expression has %d capturing %s.",
                        e.getMessage(), count, count == 1 ? "group" : "groups");
            } catch (IllegalArgumentException e) {
                return FormValidation.error("Invalid replacement: %s", e.getMessage());
            }

            for (int i = 0; i < value.length() - 1; i++) {
                if (value.charAt(i) == '\\') {
                    char escaped = value.charAt(++i);
                    if (escaped >= '0' && escaped <= '9') {
                        if (escaped - '0' <= matcher.groupCount()) {
                            return FormValidation.warning("\\%s inserts a literal digit. Did you mean $%s?", escaped, escaped);
                        }
                        return FormValidation.warning("\\%s inserts a literal digit. There is no capturing group %s.",
                                escaped, escaped);
                    }
                }
            }
            return FormValidation.ok();
        }
    }

}
