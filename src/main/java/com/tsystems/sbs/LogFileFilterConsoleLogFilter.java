package com.tsystems.sbs;

import java.io.OutputStream;
import java.io.Serial;
import java.io.Serializable;
import java.nio.charset.Charset;

import hudson.Extension;
import hudson.console.ConsoleLogFilter;
import hudson.model.Run;

@Extension
public class LogFileFilterConsoleLogFilter extends ConsoleLogFilter implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final LogFileFilterConfig config;

    @SuppressWarnings("unused") // Jenkins instantiates the @Extension via this constructor.
    public LogFileFilterConsoleLogFilter() {
        this(null);
    }

    public LogFileFilterConsoleLogFilter(LogFileFilterConfig config) {
        this.config = config;
    }

    @Override
    public OutputStream decorateLogger(Run build, OutputStream logger) {
        if (logger == null) {
            return null;
        }

        LogFileFilterConfig settings = config;
        if (settings == null) {
            // Jenkins invokes the no-argument extension for freestyle builds.
            settings = LogFileFilterConfig.get();
            if (!settings.isEnabledGlobally()) {
                return logger;
            }
        }

        Charset charset = build == null ? Charset.defaultCharset() : build.getCharset();
        String displayName = build == null ? "LogFileFilterLogger" : build.getFullDisplayName();
        return new LogFileFilterOutputStream(logger, charset, displayName, settings);
    }
}
