# Settings Reference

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
<!--MACRO{toc|fromDepth=2}-->

## Introduction

### Quick Overview

The `settings` element in the `settings.xml` file contains elements used
to define values which configure Maven execution in various ways, like
the `pom.xml`, but should not be bundled to any specific project, or
distributed to an audience. These include values such as the local
repository location, alternate remote repository servers, and
authentication information.

There are two locations where a `settings.xml` file may live:

- The Maven install: `${maven.home}/conf/settings.xml`
- A user's install: `${user.home}/.m2/settings.xml`

The former `settings.xml` is also called global settings, the latter
`settings.xml` is referred to as user settings. If both files exist,
their contents get merged, with the user-specific `settings.xml` being
dominant.

Maven 4 also reads project settings from `.mvn/settings.xml` in the project's top level directory. Because that file
is part of the project, Maven ignores the elements that belong to you rather than to the project, such as
`localRepository` and server credentials. It warns about them only when run with `-e`.

Tip: If you need to create user-specific settings from scratch, it's
easiest to copy the global settings from your Maven installation to your
`${user.home}/.m2` directory. Maven's default `settings.xml` is a
template with comments and examples so you can quickly tweak it to match
your needs.

Here is an overview of the top elements under `settings`:

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.2.0 https://maven.apache.org/xsd/settings-1.2.0.xsd">
  <localRepository/>
  <interactiveMode/>
  <offline/>
  <pluginGroups/>
  <servers/>
  <mirrors/>
  <proxies/>
  <profiles/>
  <activeProfiles/>
</settings>
```

The contents of `settings.xml` can be interpolated using the
following expressions:

1. `${user.home}` and all other system properties
2. `${env.HOME}` etc. for environment variables

Note that properties defined in profiles within `settings.xml`
cannot be used for interpolation.

## Settings Details

### Simple Values

Half of the top-level `settings` elements are simple values,
representing a range of values which describe elements of the build
system that are active full-time.

        <settings xmlns="http://maven.apache.org/SETTINGS/1.2.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
          xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.2.0 https://maven.apache.org/xsd/settings-1.2.0.xsd">
          <localRepository>${user.home}/.m2/repository</localRepository>
          <interactiveMode>true</interactiveMode>
          <offline>false</offline>
          ...
        </settings>

- **localRepository**: This value is the path of this build system's
  local repository. The default value is
  `${user.home}/.m2/repository`. This element is especially useful for
  a main build server allowing all logged-in users to build from a
  common local repository.
- **interactiveMode**: `true` if Maven should attempt to interact with
  the user for input, `false` if not. Defaults to `true`.
- **offline**: `true` if this build system should operate in offline
  mode, defaults to `false`. This element is useful for build servers
  which cannot connect to a remote repository, either because of
  network setup or security reasons.

### Plugin Groups

This element contains a list of `pluginGroup` elements, each contains a
groupId. The list is searched when a plugin is used and the groupId is
not provided in the command line. This list automatically contains
`org.apache.maven.plugins` and `org.codehaus.mojo`.

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
  ...
  <pluginGroups>
    <pluginGroup>org.eclipse.jetty</pluginGroup>
  </pluginGroups>
  ...
</settings>
```

For example, given the above settings the Maven command line may execute
`org.eclipse.jetty:jetty-maven-plugin:run` with the truncated command:

        mvn jetty:run

### Servers

The repositories for download and deployment are defined by the
[`repositories`](./pom.html#Repositories) and
[`distributionManagement`](./pom.html#Distribution_Management) elements
of the POM. However, certain settings such as `username` and `password`
should not be distributed along with the `pom.xml`. This type of
information should exist on the build server in the `settings.xml`.

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
  ...
  <servers>
    <server>
      <id>server001</id>
      <username>my_login</username>
      <password>my_password</password>
      <privateKey>${user.home}/.ssh/id_dsa</privateKey>
      <passphrase>some_passphrase</passphrase>
      <filePermissions>664</filePermissions>
      <directoryPermissions>775</directoryPermissions>
      <configuration></configuration>
    </server>
  </servers>
  ...
</settings>
```

- **id**: This is the ID of the server *(not of the user to login as)*
  that matches the `id` element of the repository/mirror that Maven
  tries to connect to.
- **username**, **password**: These elements appear as a pair denoting
  the login and password required to authenticate to this server.
- **privateKey**, **passphrase**: Like the previous two elements, this
  pair specifies a path to a private key (default is
  `${user.home}/.ssh/id_dsa`) and a `passphrase`, if required. The
  `passphrase` and `password` elements can be
  [encrypted](./guides/mini/guide-encryption.html) instead of set in plain text.
- **filePermissions**, **directoryPermissions**: When a repository
  file or directory is created on deployment, these are the
  permissions to use. The legal values of each is a three digit number
  corresponding to \*nix file permissions, e.g. 664, or 775.

*Note:* If you use a private key to login to the server, make sure you
omit the `<password>` element. Otherwise, the key will be ignored.

#### Server Aliases

Since Maven 3.10.0 and 4.0.0-rc-6 (settings model `1.3.0`), a server can declare a list
of `aliases`. This is useful when the same credentials should be used for
several repositories or mirrors with different IDs, without copying the
whole `server` element.

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.3.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.3.0 https://maven.apache.org/xsd/settings-1.3.0.xsd">
  ...
  <servers>
    <server>
      <id>company-releases</id>
      <username>my_login</username>
      <password>my_password</password>
      <aliases>
        <alias>company-snapshots</alias>
        <alias>company-mirror</alias>
      </aliases>
    </server>
  </servers>
  ...
</settings>
```

- **aliases**: For each `alias`, Maven creates an additional `server`
  entry with the same configuration as the original one, but with the
  `id` replaced by the alias and with an empty `aliases` list.
  In the example above, the servers `company-releases`,
  `company-snapshots` and `company-mirror` are available at runtime, all use the same credentials.

The additional servers are created in memory when the effective settings are built,
so they are visible to Maven and plugins like any other server
declared in `settings.xml`: you can see them with `mvn help:effective-settings`.

An alias must not be empty, and it should be unique across all server IDs
and aliases. Otherwise Maven reports a warning.

Maven 3.9.16 and earlier do not know `aliases`: they warn about an `Unrecognised tag` and ignore them, so a
repository that uses an alias as its ID gets no credentials, and a server that requires them answers with status 401.

#### Server Repository Origins

Since Maven 3.10.0 and 4.0.0, the credentials of a server are bound to the origins
(scheme, host and port) of the repositories and mirrors declared with the same
ID in `settings.xml`.

When Maven starts, it takes into account only the repositories from `settings.xml` profiles
listed in `<activeProfiles>` and mirrors. Repositories from other profiles, and repositories declared in a `pom.xml`
(in `repositories`, `pluginRepositories` or `distributionManagement`), are not known at that time.
For such a repository, Maven reports a warning, or refuses the credentials
when `maven.repository.credentialScope=strict` is set.

Since Maven 3.10.3 and 3.9.17, a deployment repository given on the command line as `id::url` with the
`altDeploymentRepository`, `altReleaseDeploymentRepository` or `altSnapshotDeploymentRepository` user property of the
[Maven Deploy Plugin](/plugins/maven-deploy-plugin/) is known when Maven starts, so the server with that ID is bound to
its origin.

The binding protects your credentials: before, Maven matched credentials only by server ID, so any `pom.xml`, including
the POM of a dependency or a parent, could declare a repository with the same ID pointing to another host and
receive your username and password. Now, once Maven knows the hosts of a server ID, its credentials are sent only
to them, and `repositoryOrigins` lets you add the hosts Maven cannot find by itself.

For such repositories, a server (settings model `1.3.0`) can declare a list of `repositoryOrigins`
its credentials may be used with:

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.3.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.3.0 https://maven.apache.org/xsd/settings-1.3.0.xsd">
  ...
  <servers>
    <server>
      <id>company-releases</id>
      <username>my_login</username>
      <password>my_password</password>
      <repositoryOrigins>
        <repositoryOrigin>https://repo.example.com</repositoryOrigin>
        <repositoryOrigin>https://mirror.example.com:8443</repositoryOrigin>
      </repositoryOrigins>
    </server>
  </servers>
  ...
</settings>
```

- **repositoryOrigins**: Each `repositoryOrigin` is written as `scheme://host` or
  `scheme://host:port`. It is an origin, not a full repository URL. If a path, query or fragment
  is given, Maven reports a warning and ignores it. A value without a scheme or host,
  or with user information, is reported as an error.
  The comparison is case-insensitive, and the default ports `80` (http) and `443` (https)
  are the same as no port.

The declared origins are added to the origins Maven finds from repositories and mirrors.
Nothing is replaced, so existing configurations keep working.
Servers created from [aliases](#Server_Aliases) get the same `repositoryOrigins`.
Maven 3.9.16 and earlier warn about an `Unrecognised tag` and ignore `repositoryOrigins`, so they keep sending
credentials by server ID only.
Maven 4.0.0-rc-7 and earlier release candidates do not support `repositoryOrigins` either. They skip the element
and report only "1 problem was encountered while building the effective settings"; run Maven with `-e` to see the
`Unrecognised tag`. Use Maven 3.10.0 or a later Maven 4 release for `repositoryOrigins`.

When a server has at least one origin, from repositories, mirrors or `repositoryOrigins`, its credentials are
not sent to a repository with the same ID at another origin.

The binding is controlled by the `maven.repository.credentialScope` user property:

| Value              | Description                                                                                        |
|--------------------|----------------------------------------------------------------------------------------------------|
| `origin` (default) | Credentials are bound to the known origins. A server without any origin works as before, with a warning. |
| `strict`           | Credentials are bound to the known origins. A server without any origin is not used.               |
| `id`               | Previous behavior: credentials are matched by server ID only.                                      |

Maven 3.9.17 and later 3.9 releases support `repositoryOrigins` and the property too, with another default:
`warn`. Credentials are matched by server ID only, as before, and Maven reports a warning wherever the `origin` scope
would not use them, so the settings can be completed before the move to Maven 3.10. The `warn` value exists in
Maven 3.9 only.

##### The `central` Server ID

`central` is the ID of the default repository, which Maven always knows, so a server with this ID is bound to
`https://repo.maven.apache.org`. Since Maven 3.10.3 it is also bound to the origins Maven Central is published to,
`https://central.sonatype.com` and `https://ossrh-staging-api.central.sonatype.com`, because `central` is the server ID
commonly used for publishing. With Maven 3.10.0 to 3.10.2, declare `https://central.sonatype.com` in the
`repositoryOrigins` of the server.

The publishing origins are bound only as long as `central` stands for the default repository alone. When a mirror or a
repository with the ID `central` is declared in `settings.xml` at another host, or the server declares its own
`repositoryOrigins`, the credentials are bound to those origins instead and are not used for Maven Central. Use
another server ID for publishing in that case, or add the publishing origin to `repositoryOrigins`. A `pom.xml` that
declares a repository `central` at another host does not receive the credentials.

For Maven 4, `repositoryOrigins` in project settings (`.mvn/settings.xml`) are ignored with a warning,
like credentials are, so a project cannot widen the set of hosts your credentials are sent to.

*Note:* The binding applies only to credentials used by Maven Resolver, for example when artifacts are downloaded
or deployed with the [Maven Deploy Plugin](/plugins/maven-deploy-plugin/). Plugins that read a server from
`settings.xml` directly, for example the [Maven Release Plugin](/plugins/maven-release-plugin/) for SCM credentials,
are not affected by it.

#### Server Tokens

Since Maven 3.10.3 and 4.0.0 (settings model `1.4.0`), a server can authenticate with a bearer `token`,
or with any number of `tokenHeaders`, for example a GitLab access token or Cloudflare Access service token:

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.4.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.4.0 https://maven.apache.org/xsd/settings-1.4.0.xsd">
  ...
  <servers>
    <server>
      <id>company-releases</id>
      <token>my_token</token>
    </server>
    <server>
      <id>gitlab-maven</id>
      <tokenHeaders>
        <tokenHeader>
          <name>Private-Token</name>
          <value>my_gitlab_token</value>
        </tokenHeader>
      </tokenHeaders>
    </server>
    <server>
      <id>cloudflare-protected</id>
      <tokenHeaders>
        <tokenHeader>
          <name>CF-Access-Client-Id</name>
          <value>my_client_id</value>
        </tokenHeader>
        <tokenHeader>
          <name>CF-Access-Client-Secret</name>
          <value>my_client_secret</value>
        </tokenHeader>
      </tokenHeaders>
    </server>
  </servers>
  ...
</settings>
```

- **token**: A bearer token, sent as `Authorization: Bearer <token>`. The `username` and `password` are then
  ignored: Maven warns if they are set.
- **tokenHeaders**: HTTP headers carrying tokens, each with the header `name` and its full `value`, sent as is,
  for example `Private-Token`, `Job-Token` or `Deploy-Token` for GitLab. A header other than `Authorization` is
  sent together with the `username` and `password`, if set; an `Authorization` header takes precedence over them,
  like `token`. A `tokenHeader` without a `value` is not sent, and Maven warns about it.

The `token` and the token header values can be [encrypted](./guides/mini/guide-encryption.html) like a password.

Maven reports an error for a token header without a name, for the same header twice in any letter case (including
`token` together with an `Authorization` token header), for a name the HTTP transports would reject or silently
drop (not a valid HTTP header name, a header the transport controls itself such as `Host`, or a name starting with
`Proxy-` or `Sec-`), and for a token that is blank or contains anything but visible ASCII characters, spaces and
tabs.

The tokens are sent with every request, only to the origin (scheme, host and port) of the repository, and only by
the HTTP transports. The Wagon transport ignores them.
Prefer them over setting the headers with `httpHeaders` in the server `configuration`: those values are not
decrypted, and they are sent to any repository with the same ID, whatever its host.

Maven 3.10.2 and earlier warn about an `Unrecognised tag` and ignore `token` and `tokenHeaders`, so the repository
gets no credentials.

#### Password Encryption

Since Maven 2.1.0, server password and passphrase encryption is available and strongly encouraged:
See details on [Guide to Password Encryption](./guides/mini/guide-encryption.html).

### Mirrors

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
  ...
  <mirrors>
    <mirror>
      <id>planetmirror.com</id>
      <name>PlanetMirror Australia</name>
      <url>http://downloads.planetmirror.com/pub/maven2</url>
      <mirrorOf>central</mirrorOf>
    </mirror>
  </mirrors>
  ...
</settings>
```

- **id**, **name**: The unique identifier and user-friendly name of
  this mirror. The `id` is used to differentiate between `mirror`
  elements and to pick the corresponding credentials from the
  [`<servers>`](#Servers) section when connecting to the mirror.
- **url**: The base URL of this mirror. The build system will use this
  URL to connect to a repository rather than the original repository
  URL.
- **mirrorOf**: The `id` of the repository that this is a mirror of.
  For example, to point to a mirror of the Maven `central` repository
  (`https://repo.maven.apache.org/maven2/`), set this element to
  `central`. More advanced mappings like `repo1,repo2` or `*,!inhouse`
  are also possible. This must not match the mirror `id`.

For a more in-depth introduction of mirrors, please read the [Guide to
Mirror Settings](./guides/mini/guide-mirror-settings.html).

### Proxies

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
  ...
  <proxies>
    <proxy>
      <id>myproxy</id>
      <active>true</active>
      <protocol>http</protocol>
      <host>proxy.somewhere.com</host>
      <port>8080</port>
      <username>proxyuser</username>
      <password>somepassword</password>
      <nonProxyHosts>*.google.com|ibiblio.org</nonProxyHosts>
    </proxy>
  </proxies>
  ...
</settings>
```

- **id**: The unique identifier for this proxy. This is used to
  differentiate between `proxy` elements.
- **active**: `true` (the default) if this proxy is active. This is useful for
  declaring a set of proxies; when several are active, Maven uses the first one
  whose protocol matches.
- **protocol**, **host**, **port**: The `protocol://host:port` of the
  proxy, separated into discrete elements.
- **username**, **password**: These elements appear as a pair denoting
  the login and password required to authenticate to this proxy
  server.
- **nonProxyHosts**: This is a list of hosts which should not be
  proxied. The delimiter of the list is the expected type of the proxy
  server; the example above is pipe delimited - comma delimited is
  also common.

### Profiles

The `profile` element in the `settings.xml` is a truncated version of
the `pom.xml` `profile` element. It consists of the `activation`,
`repositories`, `pluginRepositories` and `properties` elements. The
`profile` elements only include these four elements because they
concerns themselves with the build system as a whole (which is the role
of the `settings.xml` file), not about individual project object model
settings.

If a profile is active from `settings`, its values will override any
equivalently ID'd profiles in a POM or `profiles.xml` file.

#### Activation

Activations are the key of a profile. Like the POM's profiles, the power
of a profile comes from its ability to modify some values only under
certain circumstances; those circumstances are specified via an
`activation` element.

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
  <!-- ... -->
  <profiles>
    <profile>
      <id>test</id>
      <activation>
        <activeByDefault>false</activeByDefault>
        <jdk>21</jdk>
        <os>
          <name>Windows 10</name>
          <family>Windows</family>
          <arch>amd64</arch>
          <version>10.0.19045.5247</version>
        </os>
        <property>
          <name>mavenVersion</name>
          <value>3.9.9</value>
        </property>
        <file>
          <exists>${project.basedir}/file2.properties</exists>
          <missing>${project.basedir}/file1.properties</missing>
        </file>
      </activation>
      <!-- ... -->
    </profile>
  </profiles>
  <!-- ... -->
</settings>
```

Activation occurs when all specified criteria have been met, though not
all are required at once.

- **jdk**: `activation` has a built in, Java-centric check in the
  `jdk` element. This will activate if the test is run under a jdk
  version number that matches the prefix given. In the above example,
  `21.0.1` will match. Ranges are also supported.
  See the
  [maven-enforcer-plugin](https://maven.apache.org/enforcer/enforcer-rules/versionRanges.html)
  for more details about supported ranges.
- **os**: The `os` element can define some operating system specific
  properties shown above. See the
  [maven-enforcer-plugin](https://maven.apache.org/plugins/maven-enforcer-plugin/rules/requireOS.html)
  for more details about OS values.
- **property**: The `profile` will activate if Maven detects a
  property (a value which can be dereferenced within the POM by
  `${name}`) of the corresponding `name=value` pair.
- **file**: Finally, a given filename may activate the `profile` by
  the `existence` of a file, or if it is `missing`.

The `activation` element is not the only way that a `profile` may be
activated. The `settings.xml` file's `activeProfile` element may contain
the profile's `id`. They may also be activated explicitly through the
command line via a comma separated list after the `-P` flag (e.g.
`-P test`).

*To see which profile will activate in a certain build, use the*
`maven-help-plugin`.

        mvn help:active-profiles

#### Properties

Maven properties are value placeholder, like properties in Ant. Their
values are accessible anywhere within a POM by using the notation
`${X}`, where `X` is the property. They come in five different styles,
all accessible from the `settings.xml` file:

1. `env.X`: Prefixing a variable with "env." will return the shell's
   environment variable. For example, `${env.PATH}` contains the \$path
   environment variable (`%PATH%` in Windows).
2. `project.x`: A dot (.) notated path in the POM will contain the
   corresponding element's value. For example:
   `<project><version>1.0</version></project>` is accessible via
   `${project.version}`.
3. `settings.x`: A dot (.) notated path in the `settings.xml` will
   contain the corresponding element's value. For example:
   `<settings><offline>false</offline></settings>` is accessible via
   `${settings.offline}`.
4. Java System Properties: All properties accessible via
   `java.lang.System.getProperties()` are available as POM properties,
   such as `${java.home}`.
5. `x`: Set within a \<properties /\> element or an external files, the
   value may be used as `${someVar}`.

<!-- -->

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
  ...
  <profiles>
    <profile>
      ...
      <properties>
        <user.install>${user.home}/our-project</user.install>
      </properties>
      ...
    </profile>
  </profiles>
  ...
</settings>
```

The property `${user.install}` is accessible from a POM if this profile
is active.

#### Repositories

Repositories are remote collections of projects from which Maven uses to
populate the local repository of the build system. It is from this local
repository that Maven calls it plugins and dependencies. Different
remote repositories may contain different projects, and under the active
profile they may be searched for a matching release or snapshot
artifact.

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
  ...
  <profiles>
    <profile>
      ...
      <repositories>
        <repository>
          <id>Snapshots</id>
          <name>Snapshots</name>
          <releases>
            <enabled>false</enabled>
            <updatePolicy>always</updatePolicy>
            <checksumPolicy>warn</checksumPolicy>
          </releases>
          <snapshots>
            <enabled>true</enabled>
            <updatePolicy>never</updatePolicy>
            <checksumPolicy>fail</checksumPolicy>
          </snapshots>
          <url>https://oss.sonatype.org/content/repositories/snapshots</url>
          <layout>default</layout>
        </repository>
      </repositories>
      <pluginRepositories>
        <pluginRepository>
          <id>myPluginRepo</id>
          <name>My Plugins repo</name>
          <releases>
            <enabled>true</enabled>
          </releases>
          <snapshots>
            <enabled>false</enabled>
          </snapshots>
          <url>https://maven-central-eu....com/maven2/</url>
        </pluginRepository>
      </pluginRepositories>
      ...
    </profile>
  </profiles>
  ...
</settings>
```

- **releases**, **snapshots**: These are the policies for each type of
  artifact, Release or snapshot. With these two sets, a POM has the
  power to alter the policies for each type independent of the other
  within a single repository. For example, one may decide to enable
  only snapshot downloads, possibly for development purposes.
- **enabled**: `true` or `false` for whether this repository is
  enabled for the respective type (`releases` or `snapshots`).
- **updatePolicy**: This element specifies how often updates should
  attempt to occur. Maven will compare the local POM's timestamp
  (stored in a repository's maven-metadata file) to the remote. The
  choices are: `always`, `daily` (default), `interval:X` (where X is
  an integer in minutes) or `never`.
- **checksumPolicy**: When Maven deploys files to the repository, it
  also deploys corresponding checksum files. Your options are to
  `ignore`, `fail`, or `warn` on missing or incorrect checksums.
  The default is `fail` in Maven 4 and `warn` in Maven 3.
- **layout**: In the above description of repositories, it was
  mentioned that they all follow a common layout. This is mostly
  correct. Maven 2 has a default layout for its repositories; however,
  Maven 1.x had a different layout. Use this element to specify which
  if it is `default` or `legacy`.

#### Plugin Repositories

Repositories are home to two major types of artifacts. The first are
artifacts that are used as dependencies of other artifacts. These are
the majority of artifacts that reside within central. The other type of
artifact is plugins. Maven plugins are themselves a special type of
artifact. Because of this, plugin repositories may be separated from
other repositories (although, I have yet to hear a convincing argument
for doing so). In any case, the structure of the `pluginRepositories`
element block is similar to the `repositories` element. The
`pluginRepository` elements each specify a remote location of where
Maven can find new plugins.

### Active Profiles

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
  ...
  <activeProfiles>
    <activeProfile>env-test</activeProfile>
  </activeProfiles>
</settings>
```

The final piece of the `settings.xml` puzzle is the `activeProfiles`
element. This contains a set of `activeProfile` elements, which each
have a value of a `profile` `id`. Any `profile` `id` defined as an
`activeProfile` will be active, regardless of any environment settings.
If no matching profile is found nothing will happen. For example, if
`env-test` is an `activeProfile`, a profile in a `pom.xml` (or
`profile.xml` with a corresponding `id` will be active. If no such
profile is found then execution will continue as normal.

