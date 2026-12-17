package com.tsystems.sbs;

import hudson.util.PersistedList;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.jvnet.hudson.test.TestBuilder;
import org.jvnet.hudson.test.junit.jupiter.JenkinsSessionExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogFileFilterRestartTest {
    @RegisterExtension
    final JenkinsSessionExtension sessions = new JenkinsSessionExtension();

    @Test
    void pipelineKeepsFilteringAcrossJenkinsRestart() throws Throwable {
        checkFilteringAcrossRestart(false);
    }

    @Test
    void globalPipelineFilteringSurvivesRestartWithoutWrapper() throws Throwable {
        checkFilteringAcrossRestart(true);
    }

    private void checkFilteringAcrossRestart(boolean globalPipeline) throws Throwable {
        sessions.then(jenkins -> {
            LogFileFilterConfig config = LogFileFilterConfig.get();
            config.setEnabledGlobally(!globalPipeline);
            config.setEnabledGloballyForPipeline(globalPipeline);
            config.setRegexpPairs(new ArrayList<>(List.of(new RegexpPair("token=\\S+", "token=hidden"))));

            var job = jenkins.createProject(WorkflowJob.class, "restart");
            String script = """
                    echo 'before token=first'
                    waitUntil { currentBuild.description == 'continue' }
                    echo 'after token=second'
                    """;
            job.setDefinition(new CpsFlowDefinition(
                    globalPipeline ? script : "logFileFilter {\n" + script + "}", true));
            var scheduled = job.scheduleBuild2(0);
            assertNotNull(scheduled);
            var build = scheduled.waitForStart();
            jenkins.waitForMessage("Will try again", build);
        });
        sessions.then(jenkins -> {
            var job = jenkins.jenkins.getItemByFullName("restart", WorkflowJob.class);
            assertNotNull(job);
            var resumed = job.getBuildByNumber(1);
            assertNotNull(resumed);
            resumed.setDescription("continue");
            jenkins.assertBuildStatusSuccess(jenkins.waitForCompletion(resumed));
            jenkins.assertLogContains("before token=hidden", resumed);
            jenkins.assertLogContains("after token=hidden", resumed);
            jenkins.assertLogNotContains("token=first", resumed);
            jenkins.assertLogNotContains("token=second", resumed);
        });
    }

    @Test
    void pipelineLoadsLegacyPersistedRulesAfterUpgrade() throws Throwable {
        sessions.then(jenkins -> {
            LogFileFilterConfig config = LogFileFilterConfig.get();
            config.setEnabledGlobally(true);
            config.setEnabledDefaultRegexp(true);
            // Recreate the list type stored by the previous plugin version.
            var legacyRules = new PersistedList<RegexpPair>(config);
            legacyRules.add(new RegexpPair("token=\\S+", "token=hidden"));
            config.setRegexpPairs(legacyRules);

            // Older installations have no global Pipeline switch in their configuration.
            var file = jenkins.jenkins.getRootDir().toPath().resolve(LogFileFilterConfig.class.getName() + ".xml");
            String xml = Files.readString(file);
            String setting = "<enabledGloballyForPipeline>false</enabledGloballyForPipeline>";
            assertTrue(xml.contains(setting));
            Files.writeString(file, xml.replace(setting, ""));
        });
        sessions.then(jenkins -> {
            assertFalse(LogFileFilterConfig.get().isEnabledGloballyForPipeline());
            var job = jenkins.createProject(WorkflowJob.class, "upgrade");
            job.setDefinition(new CpsFlowDefinition("""
                    echo 'outside password=plain'
                    logFileFilter {
                        sleep 1
                        echo 'password=example token=sample'
                    }
                    """, true));
            var build = jenkins.buildAndAssertSuccess(job);
            jenkins.assertLogContains("outside password=plain", build);
            jenkins.assertLogContains("password=******** token=hidden", build);
        });
    }

    @Test
    void savedRulesFilterBuildLogsAfterRestart() throws Throwable {
        sessions.then(jenkins -> {
            LogFileFilterConfig config = LogFileFilterConfig.get();
            config.setEnabledGlobally(true);
            config.setEnabledDefaultRegexp(true);
            config.setEnabledDefaultRegexpAWS(true);
            config.setRegexpPairs(new ArrayList<>(List.of(
                    new RegexpPair("token=\\S+", "token=hidden"),
                    new RegexpPair("skip this line", ""))));
            jenkins.configRoundtrip();
        });
        sessions.then(jenkins -> {
            LogFileFilterConfig saved = LogFileFilterConfig.get();
            assertTrue(saved.isEnabledGlobally());
            assertTrue(saved.isEnabledDefaultRegexp());
            assertTrue(saved.isEnabledDefaultRegexpAWS());
            assertFalse(saved.isEnabledDefaultRegexpDD());
            assertEquals(2, saved.getRegexpPairs().size());

            var project = jenkins.createFreeStyleProject();
            project.getBuildersList().add(TestBuilder.of((build, launcher, listener) -> {
                listener.getLogger().println("password=example AWS_KEY=sample token=test");
                listener.getLogger().println("skip this line");
                listener.getLogger().println("ordinary output");
            }));
            var build = jenkins.buildAndAssertSuccess(project);
            jenkins.assertLogContains("password=******** AWS_KEY=******** token=hidden", build);
            jenkins.assertLogNotContains("skip this line", build);
            jenkins.assertLogContains("ordinary output", build);
        });
    }
}
