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

import java.io.Serializable;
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

    public Pattern getCompiledRegexp() {
        return compiledRegexp;
    }

    @SuppressWarnings("unused")
    protected Object readResolve() {
        this.compiledRegexp = Pattern.compile(this.regexp);
        return this;
    }

    @Extension
    public static class DescriptorImpl extends Descriptor<RegexpPair> {
        public String getDisplayName() { return "Regular expression and replacement string pair."; }

        @RequirePOST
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
    }

}
