package com.tsystems.sbs;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import org.jenkinsci.plugins.workflow.flow.FlowExecutionOwner;
import org.jenkinsci.plugins.workflow.log.TaskListenerDecorator;

@Extension
public class LogFileFilterPipelineFactory implements TaskListenerDecorator.Factory {
    @Override
    public TaskListenerDecorator of(@NonNull FlowExecutionOwner owner) {
        LogFileFilterConfig config = LogFileFilterConfig.get();
        if (!config.isEnabledGloballyForPipeline()) {
            return null;
        }
        return TaskListenerDecorator.fromConsoleLogFilter(new LogFileFilterConsoleLogFilter(config));
    }
}
