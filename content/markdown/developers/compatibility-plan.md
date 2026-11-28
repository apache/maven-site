<!--
Licensed to the Apache Software Foundation (ASF) under one
or more contributor license agreements.  See the NOTICE file
distributed with this work for additional information
regarding copyright ownership.  The ASF licenses this file
to you under the Apache License, Version 2.0 (the
"License"); you may not use this file except in compliance
with the License.  You may obtain a copy of the License at

http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing,
software distributed under the License is distributed on an
"AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
KIND, either express or implied.  See the License for the
specific language governing permissions and limitations
under the License.
-->

# Maven Plugins Compatibility Plan

## Scope

This page describes the system requirements plan, which consists of:

1. minimum **Java** runtime prerequisite for Maven plugins, which can be extended to shared components,
2. minimum **Maven** runtime prerequisite for plugins.

Such requirements are displayed as "System Requirements" in every plugin info report (see [this example](/plugins/maven-clean-plugin/plugin-info.html)).

Consolidated view for all LATEST plugins release is visible in a [daily generated report](https://ci-maven.apache.org/job/Maven/job/maven-box/job/maven-dist-tool/job/master/site/dist-tool-prerequisites.html).

## Maven Plan

- Until 2012, Maven 2.2.1 + Java 5 prerequisites, with plugins versions in 2.x
- Since 2012, Maven 3.0 + Java 7 prerequisites, with plugins in 3.x.y
- Since June 2020, Maven Plugin API used by plugins >= 3.1.0 + Java 8 prerequisites [Technical details](https://s.apache.org/MVN-PLUGIN-MIGRATION-3.1)
- In March 2023, Maven before 3.2.5 has been [marked as EOL](/docs/history.html#Maven_3.8.x_and_before), meaning that plugins should use 3.2.5 as minimum
- In April 2023, Maven before 3.6.3 has been [marked as EOL](/docs/history.html#Maven_3.8.x_and_before), meaning that plugins should use 3.6.3 as minimum
- In October 2025, Maven before 3.8.3 has been [marked as EOL](/docs/history.html#Maven_3.8.x_and_before), [PR#842](https://github.com/apache/maven-site/pull/842) meaning that plugins should use 3.9.0 as minimum (as per [Mailing List](https://lists.apache.org/thread/s2dvm1jg37vhrkkkplfknk494c68zfyv))
 
## Maven 4 Plan

- Since February 2024, Maven 4 after 4.0.0-alpha-12 requires Java 17 (as per [vote on the Mailing List](https://lists.apache.org/thread/bfkvvjftrxypp06yj8zj919fcz0dt2zt)).
- Maven 4.0 is about opening the door for a more ecosystem independent development of Maven itself, without leaving the users behind nor plugin maintainers.\
  Therefore, Maven 3.x plugins are expected to be compatible with Maven 4.0:
  no need to create Maven 4 plugins yet and maintain parallel Maven 3 and Maven 4 branches, unless there is a strong reason to benefit from Maven 4 specific features.
- With the release of Maven 4.0, the Maven 4 plugin API [is only experimental](https://lists.apache.org/thread.html/7dmfmy8hlvbtl7xlhfzz1mqwz08j61kw): only a few core Maven plugins like Maven Compiler Plugin have a separate -4.x branch to provide [enhanced Java Modules support](https://cwiki.apache.org/confluence/spaces/MAVEN/pages/393677487/Full+Java+Modules+Support+-+Current+State).
- The next minor version of Maven 4 will be 4.2 to align Maven's version and model version ([ML discussion](https://lists.apache.org/thread.html/sloz0jopgvwtz29m6tkzx5k6tr22h4hc), [PR](https://github.com/apache/maven/pull/13656)).
  More detailed plans on creating Maven 4 Plugins will be worked at that time.

## Context

- Maven core history with Java prerequisite is available in the [release notes](/docs/history.html)

