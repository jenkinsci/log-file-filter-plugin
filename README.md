Jenkins Log File Filter Plugin
===============================

[![Jenkins Build Status](https://ci.jenkins.io/buildStatus/icon?job=Plugins%2Flog-file-filter-plugin%2Fmain)](https://ci.jenkins.io/job/Plugins/job/log-file-filter-plugin/job/main/)
[![Jenkins Plugins](https://img.shields.io/jenkins/plugin/v/log-file-filter)](https://plugins.jenkins.io/log-file-filter/)
[![Jenkins Plugin installs](https://img.shields.io/jenkins/plugin/i/log-file-filter)](https://plugins.jenkins.io/log-file-filter/)

Log File Filter masks or removes text from Jenkins console output using regular expressions.

## Configure filtering

Open **Manage Jenkins → System → Log File Filter Global config**. Click the **?** beside either checkbox for help choosing which builds to filter.

| Enable globally for freestyle jobs and explicit `logFileFilter` blocks | Enable globally for Pipeline jobs | What gets filtered |
| --- | --- | --- |
| Off | Off | Nothing. Jenkins keeps your rules. |
| On | Off | All freestyle builds and only the steps inside `logFileFilter` blocks in Pipelines |
| Off | On | All Pipeline builds |
| On | On | All freestyle and Pipeline builds |

On upgrade, the first checkbox keeps your previous **Enable globally** setting. Global Pipeline filtering is off by default. When you enable it, existing `logFileFilter` blocks apply the rules only once.

Both options share the same rules. Select **Enable default regexp** to use the built-in rules, including password masking. Click its **?** to see the patterns and replacements. Under **Custom regexp pairs**, add a [Java regular expression](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/regex/Pattern.html) and its replacement, then click **Save**.

![Jenkins 2.580.3 system settings with both help panels open and a custom token rule](readmeImages/globalConfig.png)

## Pipeline example

With global Pipeline filtering enabled, no Jenkinsfile changes are needed. This example uses the default password rule and a custom rule that replaces `token=\S+` with `token=hidden`.

```groovy
echo 'Connecting to the test server'
echo 'password=example token=sample'
echo 'Connection successful'
```

![Jenkins 2.580.3 console output showing the masked password and token](readmeImages/consoleOutput.png)

### Filter selected steps

To filter only part of a Pipeline, enable the freestyle and explicit blocks option and leave global Pipeline filtering off. Wrap the steps you want to filter in `logFileFilter`.

```groovy
logFileFilter {
    echo 'password=example'  // Prints password=********
}
echo 'token=sample'          // Prints token=sample unchanged
```
