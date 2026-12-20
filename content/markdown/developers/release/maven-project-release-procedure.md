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

# Performing a Maven Project Release

This document covers the common release procedures used by the Maven team to perform releases.

## Prerequisites

Be sure that:

- you have a recent Git client installed and on your shell's path.
- you have JDK installed and on your shell's path to build Maven 3.9.0+. Details about minimum JDK version to build can be found here: [https://maven.apache.org/docs/history.html](/docs/history.html)
- if you receive an OutOfMemoryError during the build, make sure to have set the environment variable `MAVEN_OPTS=-Xmx512m`
- follow Apache environment configuration steps outlined at: [Publishing Maven Artifacts](https://www.apache.org/dev/publishing-maven-artifacts.html#dev-env).
- check [your Public GPG key](./pmc-gpg-keys.html) which will be used for release.

## Before you begin

If you started here, you may first want to review one of the following documents that cover the specifics of various types of releases we have in the Maven Project:

- [Releasing Maven Core](./maven-core-release.html)
- [Releasing a parent POM](./parent-pom-release.html)

### Consider updating the parent versions

If the item you are planning to release is not using the most recent version of its parent (see [parent POMs](../../pom/) index), consider taking this opportunity to update to it.

### Consider updating the project dependencies

Generally it is a good that project use tha latest available versions of used dependencies.

## Prepare release notes

We maintain release notes at **GitHub**. We use **release-drafter** to help prepare release notes.

- check all commits since the latest release. All mentioned issues should be included in release notes
- all issues and pull requests should be **assigned** to person who merged the PR
- all issues assigned to the release should be fixed and **CLOSED**
- all issues and pull requests should be assigned to milestone
- check existing issues with _Blocker_ priority. Consider fixing or changing the priority
- you should check whether groups of reported pull requests contain the correct items
- you can adjust labels in pull requests to assign them
- you can add the **skip-changelog** label to a pull request to exclude it from the release notes

Execute the **Release Drafter** workflow on **GitHub** to regenerate draft of release notes if labels were changed.

When the release is done with [ATR](#release-with-the-apache-trusted-releases-atr), the **Release Drafter** workflow
does not update the release notes draft on push while a release candidate is voted on or the release is not yet announced in `ATR`,
so items merged in that time are not added to the release notes. You do not need to disable the workflow.
A manual run of the workflow always updates the release notes draft, also in that time,
so it can add items merged after the release - check the release notes after a manual run.

When the release is done without `ATR`, you should **disable** **Release Drafter** workflow on **GitHub** to avoid adding new items to the release notes after the vote starts and before the release notes are published. Follow [Disabling and enabling a workflow](https://docs.github.com/en/actions/managing-workflow-runs-and-deployments/managing-workflow-runs/disabling-and-enabling-a-workflow)

## Check the GitHub milestone

- ensure that the milestone version matches the version you are releasing
- the current milestone will be closed, and a new one for the next version will be created automatically when you perform the release -
  do not create or close milestones by hand unless needed
- Note: For projects which maintain multiple versions, add the branch name (`branch: branch-name`) to the milestone description - all automatically created milestones will have this branch name in the description
- each branch should have only one open milestone - with more, pull requests can't be assigned to a milestone
  and the milestones are not changed when you perform the release
- when the milestones are not changed at release, a warning is shown on the **Release Drafter** workflow run page -
  check its summary

## Make sure that site compilation works

Particularly if you update the parent or if you updated your javadoc, the site compilation process may fail, or reveal a conspicuous error. It is stressful and time-consuming to discover this *after* you stage a release and then try to follow the procedure to deploy the site for review. So you may find it more pleasant to check out the state of the site before you start:

```
mvn -Preporting site site:stage
```

## Stage the Release

1. Follow the release preparation, **staging** and **closing** the repository steps outlined in [Publishing Maven Releases](https://infra.apache.org/publishing-maven-artifacts.html).

   Staging repository **MUST** be closed with message like `VOTE Maven component name x.y.z`.

2. Stage the latest documentation as explained in [deploying Maven components reference documentation](../website/deploy-component-reference-documentation.html).

## Release with the Apache Trusted Releases (ATR)

**NOTE** Project should have `ATR` configuration in the `.asf.yaml` file. 
If not, check project configuration and update `.asf.yaml` first.

Prepare local environment for `ATR Maven Plugin` usage, see [ATR Maven Plugin](https://apache.github.io/tooling-atr-maven-plugin/usage.html) for details.

1. Look for candidate project at [ATR](https://releases.apache.org/committees/maven)
2. Start a new release by providing the version
3. Upload the 'source-release' with `mvn release:perform -Ppush-to-atr` ([`push-to-atr` profile](/pom/asf/#the-push-to-atr-profile))
4. Record the closed Nexus staging repository in `ATR`
   ([Record from a staging repository](https://releases.apache.org/docs/third-party-distributions#maven-central-before-the-vote)),
   it is put into the vote email by the `{{STAGING_REPOSITORIES}}` variable
   (`ATR` displays a warning when no staging repository is recorded)
5. Start the vote and wait for the result
6. After the vote is successful, `ATR` will promote the 'source-release' to the Apache distribution area and remove superseded releases
7. Finish the release by sending the announcement in `ATR`

With `ATR`, you can skip only `Vote`, `Copy the source release to the Apache Distribution Area` and `Announce` steps, as `ATR` will take care of them, 
rest of the steps are still required to be done by the release manager.

## Call the vote

Propose a vote on the dev list with the closed issues, the issues left, the staging repository and the staging site.

This can be done either by hand or with ATR's help. For instance:

```
To: "Maven Developers List" <dev@maven.apache.org>
Subject: [VOTE] Release Apache Maven XXX Plugin version Y.Z

Hi,

We solved N issues:
https://github.com/apache/<repository-name>/issues?q=is%3Aclosed%20milestone%3A<version>

Changes since the last release:
https://github.com/apache/<repository-name>/compare/<last-tag>...<current-tag>

Staging repositories:
https://repository.apache.org/content/repositories/maven-[YOUR REPOSITORY ID]/
https://repository.apache.org/content/repositories/maven-[YOUR REPOSITORY ID]/[PATH-TO]-source-release.zip

Source release checksum(s):
[NAME-OF]-source-release.zip sha512: [SHA512SUM]

Staging site:
https://maven.apache.org/plugins-archives/maven-XXX-plugin-LATEST/

Guide to testing staged releases:
https://maven.apache.org/guides/development/guide-testing-releases.html

Vote open for at least 72 hours.

[ ] +1
[ ] +0
[ ] -1
```

## Check the vote results

If using ATR, vote result can be automated. If still doing manual vote, you can follow classical manual instructions:

The "vote is open for at least 72 hours" means that you need to wait _at least_ 72 hours before proceeding. This gives others time to test your staged release and check that everything is good, with the help of our [Guide to testing staged releases](/guides/development/guide-testing-releases.html).

If after that period you have not received enough +1 votes to reach the quorum, this doesn't mean the vote failed: it just takes a bit longer.

Copied from [Votes on Package Releases](https://www.apache.org/foundation/voting.html#ReleaseVotes).

> Votes on whether a package is ready to be released use majority approval
> -- i.e. at least three PMC members must vote affirmatively for release,
> and there must be more positive than negative votes. Releases may not be vetoed.
> Generally the community will cancel the release vote if anyone identifies serious problems,
> but in most cases the ultimate decision, lies with the individual serving as release manager.
> The specifics of the process may vary from project to project,
> but the 'minimum quorum of three +1 votes' rule is universal.

The list of PMC members is available at [https://people.apache.org/committers-by-project.html#maven-pmc](https://people.apache.org/committers-by-project.html#maven-pmc).

### Successful vote

Once a vote is **successful**, post the result to the `dev` list and cc the `PMC`. For instance:

```
To: "Maven Developers List" <dev@maven.apache.org>
CC: "Maven Project Management Committee List" <private@maven.apache.org>
Subject: [RESULT] [VOTE] Release Apache Maven XXX Plugin version Y.Z

Hi,

The vote has passed with the following result:

+1: <<list of names>>

PMC quorum: reached

I will promote the source release zip file to the Apache distribution area and the artifacts to the central repo.
```

Follow the procedure to the end.

### Unsuccessful vote

Once a vote is **unsuccessful**, post the result to the `dev` list, For instance:

```
To: "Maven Developers List" <dev@maven.apache.org>
Subject: [CANCEL] [VOTE] Release Apache Maven XXX Plugin version Y.Z

Hi,

The vote has been canceled.
```

For canceled vote the process will need to be restarted.

Be sure to:

- drop your staging repository as described in [Drop a repository](https://www.apache.org/dev/publishing-maven-artifacts.html)
- create new version for next round `Y.Z+1`
- assign issues from version `Y.Z` also to version `Y.Z+1`
- mark the `Y.Z` version as **archived**
- report found issues and assign them to version `Y.Z+1`
- fix found issues

Start the process for version `Y.Z+1` from the beginning.

## Copy the source release to the Apache Distribution Area

The official Apache release is the 'source-release' bundle distributed in `www.apache.org/dist`, as described in [Apache Release Distribution Policy](https://www.apache.org/dev/release-distribution). All releases for Maven must be copied to [the official Maven release area](https://www.apache.org/dist/maven/).

This task can also be done by ATR, but following instructions remain here for manual process reference:

The release area is maintained with svnpubsub. To deliver a release, you add it to [the subversion repository for the dist area](https://dist.apache.org/repos/dist/release/maven): add the release, its signature and sha512 checksum files, copying them from `target/checkout/target/` directory created during `mvn release:perform` step. Currently this requires to be in maven-pmc group (see [INFRA-5945](https://issues.apache.org/jira/browse/INFRA-5945)). If you are not a PMC member, drop a line to _private@maven.apache.org_ and ask them to do this step (and the next one) for you: the PMC member will get the source release bundle and its signature from Nexus staging repository and will create sha512 checksum file by hand, for example using shell:

```
for f in *.zip ; do echo -n $(sha512sum $f | cut -c -128) > $f.sha512 ; done
```

For example:

```
wagon/wagon-2.2-source-release.zip
wagon/wagon-2.2-source-release.zip.asc
wagon/wagon-2.2-source-release.zip.sha512
```

You should also run 'svn rm' as needed to clear out older releases. As per [Apache Release Policy](https://www.apache.org/legal/release-policy.html#where-do-releases-go), only the latest release on a branch should stay in the main dist areas. So long as the previous release is at least a day old, the automatic archiver will have copied it to the archive.
With `ATR`, superseded releases are removed by `ATR`.

To check that everything is ok in the dist area, dist-tool-plugin has been written and run once a day to produce ["Check Source Release" and "Check Errors" reports](https://ci-maven.apache.org/job/Maven/job/maven-box/job/maven-dist-tool/job/master/site/).

## Add the release for next board report

After committing the 3 source-release files, visit [Apache Committee Report Helper](https://reporter.apache.org/addrelease.html?maven) to add your release data with the Full Version Name and Date of Release. (You will receive an e-mail for it as well).

If you are not a PMC member, drop a line to _private@maven.apache.org_ and ask them to do this step for you if they did not do the update while adding to release area.

## Promote the release

Once the release is deemed fit for public consumption it can be transferred to a production repository where it will be available to all users.

1. See [Promoting a Repo](https://www.apache.org/dev/publishing-maven-artifacts.html#promote) for details on promotion.
2. Deploy the current website

   As above, deploy the website if appropriate and update the project site for the new release: use [Component Reference Documentation Helper](../website/component-reference-documentation-helper.html) to generate commands or see [Publishing versioned component reference documentation](../website/deploy-component-reference-documentation.html#Publishing_versioned_component_reference_documentation) for explanations. Note that not all projects follow these conventions exactly.

   In case there's an overview table with version (e.g. [plugins](/plugins/index.html), [shared](/shared/index.html), [skins](/skins/index.html)), 
   update the table: you can directly edit it on the GitHub page.
   You can run [Update Maven Release Metadata](https://github.com/apache/maven-site/actions/workflows/update-releases.yml) workflow 
   to prepare PR with updates automatically.

   For plugins and shared, you can also run `mvn -Pupdate package` of the site, then review and commit proposed `index.apt` updates.

3. Publish release notes draft in GitHub

   Check or adapt content to match what you are releasing.

   Check version and tag fulfilled in release notes - if not match with published release adjust it.

   Note: Without `ATR`, PR merged after release but before publishing can add next items to release notes draft.

   Enable **Release Drafter** workflow on **GitHub** if was disabled during vote.
   With `ATR`, the workflow starts the draft for the next version after the release is announced in `ATR`.

4. Wait for everything to sync

   1. Sync to [Maven Central](https://repo.maven.apache.org/maven2/org/apache/maven/)

      The sync into central staging from repository.apache.org occurs every 4 hours. There is a separate hourly schedule that runs which pushes from staging to the other central machines, and then updates the indexes.

   2. Sync to Maven Website

      If the project you are releasing doesn't yet use svnpubsub for site deployment, the deployment of the Maven website will [take an hour or so to sync](https://www.apache.org/dev/release-publishing.html#sync-delay).

5. Create an announcement.

   Following instructions are done for plugins: if you are releasing anything else than a plugin, you should adapt email content to match what you are releasing.

   **Note:** You must send this email from your apache email account, e.g. `YOUR\_APACHE\_USERNAME@apache.org` otherwise the email to `announce@maven.apache.org` will bounce.

   ```
   From: YOUR_APACHE_USERNAME@apache.org
   To: announce@maven.apache.org, users@maven.apache.org
   Cc: dev@maven.apache.org
   Subject: [ANN] Apache Maven XXX Plugin Y.Z Released

   The Apache Maven team is pleased to announce the release of the Apache Maven XXX Plugin, version Y.Z

   This plugin (insert short description of the plugin's purpose).

   https://maven.apache.org/plugins/maven-XXX-plugin/

   You should specify the version in your project's plugin configuration:

   <plugin>
     <groupId>org.apache.maven.plugins</groupId>
     <artifactId>maven-XXX-plugin</artifactId>
     <version>Y.Z</version>
   </plugin>

   You can download the appropriate sources etc. from the download page:

   https://maven.apache.org/plugins/maven-XXX-plugin/download.cgi

   Release Notes - Maven XXX Plugin - Version Y.Z

   (Copy Here Release Notes in Text Format from JIRA or put a link to GitHub release notes)

   Enjoy,

   -The Apache Maven team


   ```
6. If releasing the Apache Parent POM, notify `release-discuss@apache.org`: Several projects follow this list, and should be made aware of changes to the common parent. This might also be a step to take if other shared resources are released, or if plugin releases are of particular interest to that group.

   If releasing Maven Core, notify `announce@apache.org`

7. Celebrate :o)

## Check Consistency

You can also check if you (or any previous release manager) did not miss any step by looking at the [Dist Tool Check Errors report](https://ci-maven.apache.org/job/Maven/job/maven-box/job/maven-dist-tool/job/master/site/dist-tool-check-errors.html).
