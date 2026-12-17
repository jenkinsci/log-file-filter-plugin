package com.tsystems.sbs;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.console.ConsoleLogFilter;
import org.jenkinsci.plugins.workflow.steps.AbstractStepExecutionImpl;
import org.jenkinsci.plugins.workflow.steps.BodyExecutionCallback;
import org.jenkinsci.plugins.workflow.steps.BodyInvoker;
import org.jenkinsci.plugins.workflow.steps.Step;
import org.jenkinsci.plugins.workflow.steps.StepContext;
import org.jenkinsci.plugins.workflow.steps.StepDescriptor;
import org.jenkinsci.plugins.workflow.steps.StepExecution;
import org.kohsuke.stapler.DataBoundConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

/**
 * Custom pipeline step that can be used without a node and build wrapper.
 */
public class LogFileFilterStep extends Step implements Serializable {

    @Serial
    private static final long serialVersionUID = -4144901779369429596L;

    @DataBoundConstructor
    public LogFileFilterStep() {}
	
	@Override
	public StepExecution start(StepContext context) throws Exception {
		return new Execution(context);
	}

    /**
     * Execution for {@link LogFileFilterStep}.
     */
    public static class Execution extends AbstractStepExecutionImpl {

        @Serial
        private static final long serialVersionUID = -3589168947547448938L;

        protected Execution(StepContext context) {
        	super(context);
        }
        
        @Override
        public void onResume() {}
        
        /**
         * {@inheritDoc}
         */
        @Override
        public boolean start() throws Exception {
            StepContext context = getContext();
            BodyInvoker body = context.newBodyInvoker();
            LogFileFilterConfig config = LogFileFilterConfig.get();
            // Preserve the original step switch, but never apply the global Pipeline rules twice.
            if (!config.isEnabledGloballyForPipeline() && config.isEnabledGlobally()) {
                body.withContext(BodyInvoker.mergeConsoleLogFilters(
                        context.get(ConsoleLogFilter.class), new LogFileFilterConsoleLogFilter(config)));
            }
            body.withCallback(BodyExecutionCallback.wrap(context)).start();
            return false;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void stop(@NonNull Throwable cause) throws Exception {
            getContext().onFailure(cause);
        }
    }
    
    /**
     * Descriptor for {@link LogFileFilterStep}.
     */
    @Extension(optional = true)
    public static class StepDescriptorImpl extends StepDescriptor {

        @Override
        public @NonNull String getDisplayName() {
            return "LogFileFilterStep";
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String getFunctionName() {
            return "logFileFilter";
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean takesImplicitBlockArgument() {
            return true;
        }

		@Override
		public Set<? extends Class<?>> getRequiredContext() {
			return new HashSet<>();
		}

    }

}
