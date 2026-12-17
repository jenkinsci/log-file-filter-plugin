package com.tsystems.sbs;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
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
    void customRegexpValidationTargetsTheDescriptor(JenkinsRule jenkins) throws Exception {
        LogFileFilterConfig.get().setRegexpPairs(new ArrayList<>(List.of(new RegexpPair("abc", "hidden"))));
        try (var client = jenkins.createWebClient()) {
            var page = client.goTo("configure");
            var url = page.executeJavaScript(
                    "document.querySelector('input[name=\"_.regexp\"][value=\"abc\"]').targetUrl()")
                    .getJavaScriptResult().toString();
            assertTrue(url.endsWith("/descriptorByName/com.tsystems.sbs.RegexpPair/checkRegexp?value=abc"), url);
        }
    }

    @Test
    void freshInstallLeavesBuildLogsUnchanged(JenkinsRule jenkins) throws Exception {
        LogFileFilterConfig config = LogFileFilterConfig.get();
        assertNotNull(config);
        assertFalse(config.isEnabledGlobally());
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
    void masksSplitWritesAndFinalLineWithoutNewline(JenkinsRule jenkins) throws Exception {
        var config = jenkins.jenkins.getDescriptorByType(LogFileFilterConfig.class);
        assertNotNull(config);
        config.setEnabledGlobally(true);
        config.setEnabledDefaultRegexp(true);

        var output = new ByteArrayOutputStream();
        try (var stream = new LogFileFilterOutputStream(output, StandardCharsets.UTF_8, "test", config)) {
            stream.write("café pass".getBytes(StandardCharsets.UTF_8));
            stream.write("word=first\r\npassword=last".getBytes(StandardCharsets.UTF_8));
        }
        assertEquals("café password=********\r\npassword=********", output.toString(StandardCharsets.UTF_8));
    }
}
