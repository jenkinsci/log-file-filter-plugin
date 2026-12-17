package com.tsystems.sbs;

import hudson.model.Result;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.htmlunit.html.DomElement;
import org.htmlunit.html.HtmlTextInput;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.TestBuilder;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@WithJenkins
class LogFileFilterTest {
    @Test
    void customRegexpValidationReturnsFeedback(JenkinsRule jenkins) throws Exception {
        LogFileFilterConfig.get().setRegexpPairs(new ArrayList<>(List.of(new RegexpPair("abc", "hidden"))));
        try (var client = jenkins.createWebClient()) {
            var page = client.goTo("configure");
            HtmlTextInput field = page.querySelector("input[name=\"_.regexp\"][value=\"abc\"]");
            assertNotNull(field);
            client.waitForBackgroundJavaScript(5000);

            changeField(client, field, "[");
            var invalid = validationFeedback(field);
            assertTrue(invalid.contains("Invalid regular expression"), invalid);
            changeField(client, field, "(\\S*)PASSWORD=\\S*");
            var warning = validationFeedback(field);
            assertTrue(warning.contains("You can still save it."), warning);
            changeField(client, field, "AWS_[a-zA-Z_]+=\\S+");
            assertTrue(validationFeedback(field).contains("You can still save it."));
            changeField(client, field, "abc");
            assertEquals("", validationFeedback(field));
        }
    }

    @Test
    void replacementValidationFollowsTheRegexpInItsOwnPair(JenkinsRule jenkins) throws Exception {
        LogFileFilterConfig.get().setRegexpPairs(new ArrayList<>(List.of(
                new RegexpPair("(?<word>abc)", "hidden"), new RegexpPair("def", "second"))));
        try (var client = jenkins.createWebClient()) {
            var page = client.goTo("configure");
            HtmlTextInput regexp = page.querySelector("input[name=\"_.regexp\"][value=\"(?<word>abc)\"]");
            HtmlTextInput replacement = page.querySelector("input[name=\"_.replacement\"][value=\"hidden\"]");
            HtmlTextInput otherReplacement = page.querySelector("input[name=\"_.replacement\"][value=\"second\"]");
            assertNotNull(regexp);
            assertNotNull(replacement);
            assertNotNull(otherReplacement);
            client.waitForBackgroundJavaScript(5000);

            changeField(client, replacement, "$7");
            var missingGroup = validationFeedback(replacement);
            assertTrue(missingGroup.contains("group 7"), missingGroup);
            assertTrue(missingGroup.contains("1 capturing group"), missingGroup);
            assertEquals("", validationFeedback(regexp));
            assertEquals("", validationFeedback(otherReplacement));

            changeField(client, replacement, "\\1");
            var hint = validationFeedback(replacement);
            assertTrue(hint.contains("Did you mean $1?"), hint);

            for (String value : List.of("$0", "$10", "${word}", "\\$7", "\\\\1")) {
                changeField(client, replacement, value);
                assertEquals("", validationFeedback(replacement), value);
            }
            for (String value : List.of("${missing}", "$", "\\")) {
                changeField(client, replacement, value);
                assertTrue(validationFeedback(replacement).contains("Invalid replacement"), value);
            }

            changeField(client, replacement, "$1");
            assertEquals("", validationFeedback(replacement));
            changeField(client, regexp, "abc");
            assertTrue(validationFeedback(replacement).contains("0 capturing groups"));
            assertEquals("", validationFeedback(otherReplacement));

            changeField(client, replacement, "\\1");
            var literalDigit = validationFeedback(replacement);
            assertTrue(literalDigit.contains("There is no capturing group 1"), literalDigit);
            assertFalse(literalDigit.contains("Did you mean"), literalDigit);

            changeField(client, replacement, "$0");
            jenkins.submit(page.getFormByName("config"));
            var savedPairs = LogFileFilterConfig.get().getRegexpPairs();
            assertEquals(List.of("abc", "def"), savedPairs.stream().map(RegexpPair::getRegexp).toList());
            assertEquals(List.of("$0", "second"), savedPairs.stream().map(RegexpPair::getReplacement).toList());
        }
    }

    private void changeField(JenkinsRule.WebClient client, HtmlTextInput field, String value) {
        field.setValue(value);
        field.fireEvent("change");
        client.waitForBackgroundJavaScript(5000);
    }

    private String validationFeedback(HtmlTextInput field) {
        DomElement entry = field.getFirstByXPath(
                "ancestor::div[contains(concat(' ', normalize-space(@class), ' '), ' jenkins-form-item ')][1]");
        return entry.querySelector(".validation-error-area").getTextContent();
    }

    @Test
    void freshInstallLeavesBuildLogsUnchanged(JenkinsRule jenkins) throws Exception {
        LogFileFilterConfig config = LogFileFilterConfig.get();
        assertNotNull(config);
        assertFalse(config.isEnabledGlobally());
        assertFalse(config.isEnabledGloballyForPipeline());
        assertFalse(config.isEnabledDefaultRegexp());
        assertFalse(config.isEnabledDefaultRegexpAWS());
        assertFalse(config.isEnabledDefaultRegexpDD());
        assertTrue(config.getRegexpPairs().isEmpty());

        var project = jenkins.createFreeStyleProject();
        project.getBuildersList().add(TestBuilder.of((build, launcher, listener) ->
                listener.getLogger().println("password=example")));
        jenkins.assertLogContains("password=example", jenkins.buildAndAssertSuccess(project));
    }

    @Test
    void disablingGlobalFilteringKeepsConfiguredRules(JenkinsRule jenkins) throws Exception {
        LogFileFilterConfig config = LogFileFilterConfig.get();
        config.setEnabledGlobally(true);
        config.setEnabledDefaultRegexp(true);
        config.setRegexpPairs(new ArrayList<>(List.of(new RegexpPair("token=\\S+", "token=hidden"))));

        var project = jenkins.createFreeStyleProject();
        String original = "password=example token=sample";
        String masked = "password=******** token=hidden";
        project.getBuildersList().add(TestBuilder.of((build, launcher, listener) ->
                listener.getLogger().println(original)));

        jenkins.assertLogContains(masked, jenkins.buildAndAssertSuccess(project));
        config.setEnabledGlobally(false);
        jenkins.assertLogContains(original, jenkins.buildAndAssertSuccess(project));
        config.setEnabledGlobally(true);
        jenkins.assertLogContains(masked, jenkins.buildAndAssertSuccess(project));
    }

    @Test
    void pipelineWorksWithoutConfiguredRules(JenkinsRule jenkins) throws Exception {
        var job = jenkins.createProject(WorkflowJob.class, "unconfigured");
        job.setDefinition(new CpsFlowDefinition("""
                logFileFilter {
                    echo 'password=example'
                    sleep 1
                    echo 'resumed password=example'
                }
                """, true));

        // Run before touching the plugin settings, then after saving the defaults.
        assertUnfilteredPipeline(jenkins, job);
        jenkins.configRoundtrip();
        assertUnfilteredPipeline(jenkins, job);

        LogFileFilterConfig.get().setEnabledGlobally(true);
        assertUnfilteredPipeline(jenkins, job);

        LogFileFilterConfig.get().setEnabledGloballyForPipeline(true);
        assertUnfilteredPipeline(jenkins, job);
    }

    private void assertUnfilteredPipeline(JenkinsRule jenkins, WorkflowJob job) throws Exception {
        var build = jenkins.buildAndAssertSuccess(job);
        jenkins.assertLogContains("resumed password=example", build);
    }

    @Test
    void pipelineFiltersOnlyInsideTheBlock(JenkinsRule jenkins) throws Exception {
        LogFileFilterConfig config = LogFileFilterConfig.get();
        config.setEnabledGlobally(true);
        config.setEnabledDefaultRegexp(true);

        var job = jenkins.createProject(WorkflowJob.class, "pipeline");
        job.setDefinition(new CpsFlowDefinition("""
                echo 'before password=first'
                logFileFilter {
                    echo 'inside password=secret'
                }
                echo 'after password=last'
                """, true));

        var build = jenkins.buildAndAssertSuccess(job);
        jenkins.assertLogContains("before password=first", build);
        jenkins.assertLogContains("inside password=********", build);
        jenkins.assertLogNotContains("password=secret", build);
        jenkins.assertLogContains("after password=last", build);
    }

    @Test
    void globalPipelineFilteringIsIndependentAndRunsOnce(JenkinsRule jenkins) throws Exception {
        var config = LogFileFilterConfig.get();
        config.setEnabledGloballyForPipeline(true);
        config.setEnabledDefaultRegexp(true);
        // A second pass would turn marker! into marker!!.
        config.setRegexpPairs(new ArrayList<>(List.of(new RegexpPair("marker", "marker!"))));
        jenkins.configRoundtrip();
        assertTrue(config.isEnabledGloballyForPipeline());
        assertFalse(config.isEnabledGlobally());

        var freestyle = jenkins.createFreeStyleProject();
        freestyle.getBuildersList().add(TestBuilder.of((build, launcher, listener) ->
                listener.getLogger().println("marker password=plain")));
        jenkins.assertLogContains("marker password=plain", jenkins.buildAndAssertSuccess(freestyle));

        var job = jenkins.createProject(WorkflowJob.class, "global");
        job.setDefinition(new CpsFlowDefinition("""
                echo 'before marker password=first'
                logFileFilter {
                    echo 'inside marker password=secret'
                    logFileFilter {
                        echo 'nested marker password=inner'
                    }
                }
                echo 'after marker password=last'
                """, true));

        assertFilteredOnce(jenkins, job);
        config.setEnabledGlobally(true);
        jenkins.assertLogContains("marker! password=********", jenkins.buildAndAssertSuccess(freestyle));
        assertFilteredOnce(jenkins, job);

        config.setEnabledGloballyForPipeline(false);
        config.setEnabledGlobally(false);
        var build = jenkins.buildAndAssertSuccess(job);
        jenkins.assertLogContains("before marker password=first", build);
        jenkins.assertLogContains("inside marker password=secret", build);
        jenkins.assertLogContains("after marker password=last", build);
    }

    private void assertFilteredOnce(JenkinsRule jenkins, WorkflowJob job) throws Exception {
        var build = jenkins.buildAndAssertSuccess(job);
        jenkins.assertLogContains("before marker! password=********", build);
        jenkins.assertLogContains("inside marker! password=********", build);
        jenkins.assertLogContains("nested marker! password=********", build);
        jenkins.assertLogContains("after marker! password=********", build);
        jenkins.assertLogNotContains("marker!!", build);
        jenkins.assertLogNotContains("password=secret", build);
    }

    @Test
    void globalPipelineFiltersAgentOutput(JenkinsRule jenkins) throws Exception {
        var agent = jenkins.createOnlineSlave();
        var job = globalPipeline(jenkins, """
                node('%s') {
                    if (isUnix()) {
                        sh 'echo agent password=remote'
                    } else {
                        bat '@echo agent password=remote'
                    }
                }
                """.formatted(agent.getNodeName()));
        var build = jenkins.buildAndAssertSuccess(job);
        jenkins.assertLogContains("agent password=********", build);
        jenkins.assertLogNotContains("password=remote", build);
    }

    @Test
    void globalPipelineFiltersParallelBranches(JenkinsRule jenkins) throws Exception {
        var job = globalPipeline(jenkins, """
                parallel left: {
                    echo 'left password=one'
                    sleep 1
                    echo 'resumed password=two'
                }, right: {
                    echo 'right password=three'
                }
                """);
        var build = jenkins.buildAndAssertSuccess(job);
        jenkins.assertLogContains("left password=********", build);
        jenkins.assertLogContains("resumed password=********", build);
        jenkins.assertLogContains("right password=********", build);
        jenkins.assertLogNotContains("password=one", build);
        jenkins.assertLogNotContains("password=two", build);
        jenkins.assertLogNotContains("password=three", build);
    }

    @Test
    void globalPipelineRemovesWholeLines(JenkinsRule jenkins) throws Exception {
        LogFileFilterConfig.get().setRegexpPairs(new ArrayList<>(List.of(new RegexpPair("discard me", ""))));
        var job = globalPipeline(jenkins, """
                echo '''keep first
                discard me
                keep last'''
                """);
        var build = jenkins.buildAndAssertSuccess(job);
        jenkins.assertLogContains("keep first\nkeep last", build);
        jenkins.assertLogNotContains("discard me", build);
    }

    @Test
    void globalPipelineFiltersFailedBuild(JenkinsRule jenkins) throws Exception {
        var job = globalPipeline(jenkins, """
                echo 'before failure password=first'
                error 'failed password=second'
                """);
        var scheduled = job.scheduleBuild2(0);
        assertNotNull(scheduled, "Jenkins did not schedule the pipeline");
        var build = jenkins.assertBuildStatus(Result.FAILURE, scheduled.get());
        jenkins.assertLogContains("before failure password=********", build);
        jenkins.assertLogContains("failed password=********", build);
        jenkins.assertLogNotContains("password=first", build);
        jenkins.assertLogNotContains("password=second", build);
    }

    private WorkflowJob globalPipeline(JenkinsRule jenkins, String script) throws Exception {
        var config = LogFileFilterConfig.get();
        config.setEnabledGloballyForPipeline(true);
        config.setEnabledDefaultRegexp(true);
        var job = jenkins.createProject(WorkflowJob.class, "global");
        job.setDefinition(new CpsFlowDefinition(script, true));
        return job;
    }

    @Test
    void awsCheckboxControlsJsonMasking(JenkinsRule jenkins) throws Exception {
        var config = jenkins.jenkins.getDescriptorByType(LogFileFilterConfig.class);
        config.setEnabledGlobally(true);
        String line = "{\"Token\":\"example\"}\n";
        var output = new ByteArrayOutputStream();
        for (boolean enabled : List.of(false, true)) {
            config.setEnabledDefaultRegexpAWS(enabled);
            try (var stream = new LogFileFilterOutputStream(output, StandardCharsets.UTF_8, "test", config)) {
                stream.write(line.getBytes(StandardCharsets.UTF_8));
            }
        }
        assertEquals(line + "{\"Token\":\"********\"}\n", output.toString(StandardCharsets.UTF_8));
    }

    @Test
    void masksMultipleDefaultAndCustomCredentialsOnOneLine(JenkinsRule jenkins) throws Exception {
        var config = jenkins.jenkins.getDescriptorByType(LogFileFilterConfig.class);
        config.setEnabledGlobally(true);
        config.setEnabledDefaultRegexp(true);
        config.setEnabledDefaultRegexpAWS(true);
        config.setEnabledDefaultRegexpDD(true);
        config.setRegexpPairs(new ArrayList<>(List.of(new RegexpPair("token=\\S+", "token=hidden"))));

        String input = "https://user:secret@example.com password=secret AWS_KEY=secret DD "
                + "a".repeat(32) + " token=secret " + "b".repeat(40) + " " + "c".repeat(32) + " end\n";
        var output = new ByteArrayOutputStream();
        try (var stream = new LogFileFilterOutputStream(output, StandardCharsets.UTF_8, "test", config)) {
            stream.write(input.getBytes(StandardCharsets.UTF_8));
            assertEquals("https://user:********@example.com password=******** AWS_KEY=******** DD "
                    + "******** token=hidden ******** ******** end\n", output.toString(StandardCharsets.UTF_8));
        }
    }

    @Test
    void masksSplitWritesAndFinalLineWithoutNewline(JenkinsRule jenkins) throws Exception {
        var config = jenkins.jenkins.getDescriptorByType(LogFileFilterConfig.class);
        assertNotNull(config);
        config.setEnabledDefaultRegexp(true);

        var output = new ByteArrayOutputStream();
        try (var stream = new LogFileFilterOutputStream(output, StandardCharsets.UTF_8, "test", config)) {
            stream.write("café pass".getBytes(StandardCharsets.UTF_8));
            stream.write("word=first\r\npassword=last".getBytes(StandardCharsets.UTF_8));
        }
        assertEquals("café password=********\r\npassword=********", output.toString(StandardCharsets.UTF_8));
    }
}
