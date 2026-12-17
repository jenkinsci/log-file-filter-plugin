Jenkins Log File Filter Plugin
===============================

[![Jenkins Build Status](https://ci.jenkins.io/buildStatus/icon?job=Plugins%2Flog-file-filter-plugin%2Fmain)](https://ci.jenkins.io/job/Plugins/job/log-file-filter-plugin/job/main/)
[![Jenkins Plugins](https://img.shields.io/jenkins/plugin/v/log-file-filter)](https://plugins.jenkins.io/log-file-filter/)
[![Jenkins Plugin installs](https://img.shields.io/jenkins/plugin/i/log-file-filter)](https://plugins.jenkins.io/log-file-filter/)


This plugin allows filtering Jenkins' console output by means of regular expressions. Some expressions are included by default; to see which are the default expressions go to the Jenkins global settings and click the "Enable default regexp" help icon. They can be turned off by unchecking the "Enable default regexp" checkbox.

To define a custom filter, go to the Jenkins global settings and add a new entry in the "Custom regexp pairs" setting. The regexes follow the conventions explained in [the Java "Pattern" class](https://docs.oracle.com/javase/8/docs/api/java/util/regex/Pattern.html#sum).

# Configuring the plugin

Both settings use the same default and custom rules.

- **Enable globally for freestyle jobs and explicit logFileFilter blocks** preserves the behavior of the original **Enable globally** setting.
- **Enable globally for Pipeline jobs** filters Pipeline logs without requiring Jenkinsfile changes. This option is off by default, including after an upgrade.

Select both to filter both job types. Clear both to disable filtering without losing your rules.

![Global configuration](readmeImages/globalConfig.png "Global configuration")

![Global configuration](readmeImages/projectConfigWindowsBatch.png "Sample logging")
 
![Global configuration](readmeImages/consoleOutput.png "Console output")


# Pipeline usage

When global Pipeline filtering is enabled, existing `logFileFilter` blocks run the same rules only once.

To filter selected parts of a Pipeline, enable the first option only and wrap those steps in `logFileFilter` as shown below.

```groovy
...
logFileFilter {
    ...
  echo 'This is a filtered SECRET'
    ...
}
echo 'Log file filter is not active here SECRET'
...
```
