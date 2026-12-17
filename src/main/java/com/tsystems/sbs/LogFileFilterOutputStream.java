package com.tsystems.sbs;

import hudson.console.LineTransformationOutputStream;
import org.apache.commons.io.IOUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * This class deals with the actual filtering of the console using the configured regexes. Bear in mind that for now
 * only one line expressions are possible.
 *
 * @author ccapdevi
 *
 */
public class LogFileFilterOutputStream extends LineTransformationOutputStream {
    private static final Logger LOGGER = Logger.getLogger(LogFileFilterOutputStream.class.getName());

    //Logging
    private final OutputStream logger;
    private final Charset charset;
    //Global settings
    private final boolean isEnabledGlobally;
    private final List<RegexpPair> defaultRegexpPairs;
    private final List<RegexpPair> customRegexpPairs;
    private final String jobName;
	
	private final Pattern AT_LEAST_ONE_NON_WHITESPACE_PATTERN = Pattern.compile(".*\\S.*\\r?\\n?");


    public LogFileFilterOutputStream(OutputStream out, Charset charset, String jobName, LogFileFilterConfig config) {
        this.jobName = jobName;
        this.logger = out;
        this.charset = charset;
        
        if (config == null) {
        	LOGGER.log(Level.FINE, "Loading global Log File Filter configuration.");
        	config = LogFileFilterConfig.get();
        }

		isEnabledGlobally = config.isEnabledGlobally();

        if (isEnabledGlobally) {
            // Load regexes
            customRegexpPairs = config.getRegexpPairs();
            defaultRegexpPairs = new ArrayList<>();
            if (config.isEnabledDefaultRegexp()) {
                defaultRegexpPairs.addAll(DefaultRegexpPairs.getDefaultRegexes());
            }
            if (config.isEnabledDefaultRegexpAWS()) {
                defaultRegexpPairs.addAll(DefaultRegexpPairs.getDefaultRegexesAWS());
            }
            if (config.isEnabledDefaultRegexpDD()) {
                defaultRegexpPairs.addAll(DefaultRegexpPairs.getDefaultRegexesDD());
            }

            // Log defaultRegexpPairs
            for (RegexpPair pair : defaultRegexpPairs) {
                LOGGER.log(Level.CONFIG, pair.toString());
            }
        } else {
            customRegexpPairs = Collections.emptyList();
            defaultRegexpPairs = Collections.emptyList();
        }
    }

    @Override
    public void close() throws IOException {
        try {
            // need to send the final EOL before closing the actual sink.
            super.close();
        } finally {
            // seems we need to do this, see JENKINS-45057.
            IOUtils.closeQuietly(logger);
        }
    }

    @Override
    protected void eol(byte[] bytes, int len) throws IOException {
        boolean changed = false;
        
        if (isEnabledGlobally) {
            String line = new String(bytes, 0, len, charset);

            for (RegexpPair regexpPair : defaultRegexpPairs) {
                String newLine = filterLine(line, regexpPair);
                if (newLine != null) {
                    changed = true;
                    line = newLine;
                }
            }

            for (RegexpPair regexpPair : customRegexpPairs) {
                String newLine = filterLine(line, regexpPair);
                if (newLine != null) {
                    changed = true;
                    line = newLine;
                }
            }

            if (changed) {
                if (LOGGER.isLoggable(Level.FINE)) {
                    LOGGER.log(Level.FINE, 
                            "Filtered logfile for {0} output ''{1}''.", new Object[]{jobName, line});
                }
				
                if (AT_LEAST_ONE_NON_WHITESPACE_PATTERN.matcher(line).matches()) {
                    logger.write(line.getBytes(charset));
                }
            } else {
                // no change, write the bytes as-is to avoid messing with the encoding
                logger.write(bytes, 0, len);
            }
        } else {
            logger.write(bytes, 0, len);
        }

    }

    private String filterLine(String line, RegexpPair regexpPair) {
        String result = null;
        try {
            Pattern pattern = regexpPair.getCompiledRegexp();
            Matcher matcher = pattern.matcher(line);
            if (matcher.find()) {
                result = matcher.replaceAll(regexpPair.getReplacement());
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, 
                    "Exception when wrapping log output for " + jobName + 
                    " in line '" + line + "' got: '" + e + "'.", e);
        }
        return result;
    }
}
