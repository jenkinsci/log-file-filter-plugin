package com.tsystems.sbs;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import hudson.Extension;
import jenkins.model.GlobalConfiguration;
import org.kohsuke.stapler.DataBoundSetter;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * This class deals with the plugin configuration and persistence of the data.
 *
 * @author ccapdevi
 *
 */
@Extension
public class LogFileFilterConfig extends GlobalConfiguration implements Serializable {

    @Serial
	private static final long serialVersionUID = 5850114662289551496L;

	private static final Logger LOGGER = Logger.getLogger(LogFileFilterConfig.class.getName());
    
    public static LogFileFilterConfig get() {
    	final LogFileFilterConfig config;
    	try {
    		config = GlobalConfiguration.all().get(LogFileFilterConfig.class);
    	} catch (IllegalStateException e) {
    		LOGGER.log(Level.SEVERE, "Config not found! " + e);
    		throw e;
    	}
    	LOGGER.log(Level.CONFIG, "Found config.");
    	return config;
    }

    /**
     * Enables freestyle filtering and the original logFileFilter step.
     */
    private boolean enabledGlobally;
    private boolean enabledGloballyForPipeline;

    public boolean isEnabledGloballyForPipeline() {
        return enabledGloballyForPipeline;
    }

    @DataBoundSetter
    public void setEnabledGloballyForPipeline(boolean enabledGloballyForPipeline) {
        this.enabledGloballyForPipeline = enabledGloballyForPipeline;
        save();
    }

    /**
     * Determines whether the regexp replacements which come fixed with the plugin are enabled.
     */
    private boolean enabledDefaultRegexp;
    private boolean enabledDefaultRegexpAWS;
    private boolean enabledDefaultRegexpDD;

    /**
     * Represents the custom regexp pairs specified by the user in the global settings.
     */
    private List<RegexpPair> regexpPairs = new ArrayList<>();

    @SuppressFBWarnings("MC_OVERRIDABLE_METHOD_CALL_IN_CONSTRUCTOR")
    public LogFileFilterConfig() {
        load();
        // Older settings may contain a PersistedList, which Pipeline cannot serialize.
        regexpPairs = new ArrayList<>(regexpPairs);
    }

    public boolean isEnabledGlobally() {
        return enabledGlobally;
    }

    @DataBoundSetter
    public void setEnabledGlobally(boolean enabledGlobally) {
        this.enabledGlobally = enabledGlobally;
        save();
    }

    public boolean isEnabledDefaultRegexp() {
        return enabledDefaultRegexp;
    }

    public boolean isEnabledDefaultRegexpAWS() {
        return enabledDefaultRegexpAWS;
    }

    public boolean isEnabledDefaultRegexpDD() {
        return enabledDefaultRegexpDD;
    }

    @DataBoundSetter
    public void setEnabledDefaultRegexp(boolean enabledDefaultRegexp) {
        this.enabledDefaultRegexp = enabledDefaultRegexp;
        save();
    }

    @DataBoundSetter
    public void setEnabledDefaultRegexpAWS(boolean enabledDefaultRegexpAWS) {
        this.enabledDefaultRegexpAWS = enabledDefaultRegexpAWS;
        save();
    }

    @DataBoundSetter
    public void setEnabledDefaultRegexpDD(boolean enabledDefaultRegexpDD) {
        this.enabledDefaultRegexpDD = enabledDefaultRegexpDD;
        save();
    }

    public List<RegexpPair> getRegexpPairs() {
        return regexpPairs;
    }

    @DataBoundSetter
    public void setRegexpPairs(List<RegexpPair> regexpPairs) {
        this.regexpPairs = regexpPairs;
        save();
    }

}
