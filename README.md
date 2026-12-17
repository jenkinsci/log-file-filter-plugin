Jenkins Log File Filter Plugin
===============================

[![Jenkins Build Status](https://ci.jenkins.io/buildStatus/icon?job=Plugins%2Flog-file-filter-plugin%2Fmain)](https://ci.jenkins.io/job/Plugins/job/log-file-filter-plugin/job/main/)
[![Latest plugin release](https://img.shields.io/jenkins/plugin/v/log-file-filter?label=release&logo=jenkins)](https://plugins.jenkins.io/log-file-filter/releases/)
[![Minimum Jenkins version for the latest release](https://img.shields.io/badge/dynamic/json?url=https%3A%2F%2Fplugins.jenkins.io%2Fapi%2Fplugin%2Flog-file-filter&query=%24.requiredCore&label=requires%20Jenkins&color=blue)](https://plugins.jenkins.io/log-file-filter/)
[![Jenkins Plugin installs](https://img.shields.io/jenkins/plugin/i/log-file-filter?label=installs)](https://plugins.jenkins.io/log-file-filter/)

Log File Filter masks or removes text from Jenkins console output using regular expressions.

Use it alongside [Jenkins credentials masking](https://www.jenkins.io/blog/2019/02/21/credentials-masking/). A tool may print a secret in a different form, such as a Base64-encoded HTTP Basic credential or a URL-encoded token. A custom rule can mask the value by matching the header or field around it.

## Configure filtering

Open **Manage Jenkins → System → Log File Filter Global config**. Click the **?** beside either checkbox for help choosing which builds to filter.

| What you want to filter | Freestyle jobs and explicit `logFileFilter` blocks | Pipeline jobs |
| --- | :---: | :---: |
| All freestyle and Pipeline builds | On | On |
| All Pipeline builds only | Off | On |
| All freestyle builds and selected Pipeline steps | On | Off |
| Nothing, while keeping your rules | Off | Off |

On upgrade, the first checkbox keeps your previous **Enable globally** setting. Global Pipeline filtering is off by default. When you enable it, existing `logFileFilter` blocks apply the rules only once.

Both options share the same rules. Choose at least one rule, then click **Save**.

- Select **Enable default regexp** to mask passwords such as `password=example`. Click its **?** to see all built-in patterns and replacements.
- Select the AWS or Datadog checkboxes to enable their respective rules.
- Under **Custom regexp pairs**, click **Add** and enter a [Java regular expression](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/regex/Pattern.html) and its replacement.

![Jenkins 2.580.3 system settings with both help panels open and a custom token rule](readmeImages/globalConfig.png)

## Custom rules for encoded values

Enter these examples directly in the **Regexp** and **Replacement** fields. The parentheses capture the part to keep, and `$1` puts it back in the output.

| Regexp | Replacement | Example console output before filtering |
| --- | --- | --- |
| `(?i)(Authorization:\s*Basic\s+)\S+` | `$1********` | `Authorization: Basic ZGVtbzpwYXNz` |
| `([?&]access_token=)[^&\s#]+` | `$1********` | `/api?access_token=a%2Bb%3D&limit=5` |

With these rules, the same lines appear as:

```text
Authorization: Basic ********
/api?access_token=********&limit=5
```

Rules run one line at a time. A value printed without the expected header or field name, or split across lines, can still appear in the log. Test rules with dummy data and avoid printing credentials whenever possible.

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
