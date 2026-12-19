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

# Guide to Maven Classloading

This is a description of the classloader hierarchy in Maven.

![Maven classloader hierarchy showing ClassWorlds bootstrap, Maven Core, core extensions and the Maven API, and project build extensions and plugins](../../../resources/images/maven-classloading.png)

<!-- MACRO{toc|section=1|fromDepth=2} -->

## Overview

Maven uses the [Plexus Classworlds](https://codehaus-plexus.github.io/plexus-classworlds/) classloading framework to create the classloader graph. If you look in your `${maven.home}/boot` directory, you will see a single JAR, the Classworlds JAR that boots the classloader graph. The Classworlds JAR is the only element of the Java `CLASSPATH`. Classworlds builds the other classloaders, which it calls realms.

Each realm exposes

1. optionally some classes imported from 0..n other classloaders
2. optionally some classes from a directory or JAR
3. one parent classloader

The search order is always as given above.

## Platform Classloader

This classloader exposes all JRE classes.

## System Classloader

This classloader is also called the ClassWorlds bootstrap classloader. The calling environment creates and manages it: the JVM launcher, an integration testing harness, and so on.

During a normal command line Maven invocation, this is the JVM system classloader. It contains the classes from `${maven.home}/boot/plexus-classworlds-*.jar` and the `-javaagent` classes, and it imports the platform classloader.

## Core Classloader

The next classloader down the graph contains the core requirements of Maven. **Maven uses it internally but plugins do not**. The core classloader has the libraries in `${maven.home}/lib`. In general these are Maven libraries. For example, instances of [`MavenProject`](/ref/current/apidocs/org/apache/maven/project/MavenProject.html) belong to this classloader.

Maven sets this classloader as the "container realm" in the Plexus container instance, unless it creates the [Maven Extensions Classloader](#Maven_Extensions_Classloader).

The file `${maven.home}/bin/m2.conf` configures the contents of this classloader, which typically include `${maven.home}/lib/ext/*.jar` and `${maven.home}/lib/*.jar`.

Maven loads the JARs in `${maven.home}/lib/ext` into this classloader, so they are available to Maven Core. Plugins reach classes in this classloader only through the [API Classloader](#API_Classloader). Other ways to register extensions create separate classloaders. See [Core Extensions](#Core_Extensions) and [Using Extensions](./guide-using-extensions.html).

## Core Extensions

Core extensions enable Maven Core to load additional components as part of a build session.

A separate classloader loads each core extension. Core extensions cannot share classes with each other. Each core extension classloader uses the Maven Core classloader as its parent, so it has access to both the exported and the internal Maven Core classes.

A core extension can export packages and artifacts. An export makes classes of the extension visible outside its own classloader, through the [API Classloader](#API_Classloader). Packages that the extension does not export stay private to its classloader. The extension declares its exports in a `META-INF/maven/extension.xml` descriptor, described in [Exported Artifacts and Packages](#Exported_Artifacts_and_Packages). Without the descriptor, the extension exports nothing but can still contribute components to Maven Core extension points.

You configure core extensions in the `.mvn/extensions.xml` file at the top level of the project:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<extensions>
  <extension>
    <groupId>...</groupId>
    <artifactId>...</artifactId>
    <version>...</version>
  </extension>
  <extension>...</extension>
  ...
</extensions>
```

Maven loads core extensions when it starts and disposes of them when it shuts down. [Using Extensions](./guide-using-extensions.html) describes the other ways to register an extension.

## Maven Extensions Classloader

The Maven Extensions classloader aggregates the packages that all core extension realms export. It also loads the additional classpath entries that the `-Dmaven.ext.class.path` command line parameter specifies.

Maven creates this classloader only when core extensions are configured for the build. When it exists, Maven sets it as the "container realm" in the Plexus container instance, replacing the Core Classloader in that role.

## API Classloader

The API classloader aggregates exported packages from both the Maven Core classloader and any core extension classloaders. It does not include any classes directly.

The main API is listed in [Maven Core Extensions Reference](/ref/current/maven-core/core-extensions.html).

The Maven API classloader uses an approximation of the JVM Bootstrap classloader as its parent. There is no public API to access the JVM Bootstrap classloader, so Maven approximates it with `ClassLoader.getSystemClassLoader().getParent()`. This parent contains no application or javaagent classes, so the Maven API classpath stays consistent regardless of how the Maven JVM was launched.

## Build Extension Classloaders

![Build extension classloader importing from the Maven API classloader](../../../resources/images/buildExtensionClassRealm.PNG)

Maven creates a dedicated classloader for each plugin marked with `<extensions>true</extensions>` and for each [build extension](/ref/current/maven-model/maven.html#class_extension) listed in the `extensions` section of the POM, with the exception of the legacy extensions described under [Project Classloaders](#Project_Classloaders). These classloaders are isolated: a build extension has no access to other build extensions. Each one imports everything from the API classloader. While it creates the classloader, Maven registers all JSR 330 or Plexus components that the underlying JAR declares in the global Plexus container. Maven also wires all component references in the plugin descriptor from the underlying Plexus container. Build extensions have limited effect because Maven loads them late.

A build extension gets its own classloader when it either consists of multiple artifacts or includes a `META-INF/maven/extension.xml` descriptor. Maven loads each such extension in a fully isolated classloader, so extensions cannot share classes or inject components into each other. The classloader uses the ClassWorlds bootstrap classloader as its parent, which gives build extensions access to `-javaagent` classes.

Maven guarantees that one and only one extension classloader loads each distinct extension of this kind, identified by groupId, artifactId, version and set of dependencies. Maven wires that classloader to all projects that use the extension.

## Project Classloaders

Maven creates one project classloader per Maven project, identified by its coordinates. The project classloader imports the API classloader. In addition it exposes all classes from all build extension classloaders that are bound to the current project. Maven releases the project classloader only when it disposes of the container. During the build outside Mojo executions, Maven sets the thread's context classloader to the project classloader.

Maven loads legacy Maven 2.x build extensions directly into the project classloader instead of a separate extension classloader. A legacy extension consists of a single artifact and does not include a `META-INF/maven/extension.xml` descriptor.

Maven guarantees that there is one and only one project classloader for each unique set of project build extensions. All projects that have that set of build extensions share the same classloader.

## Plugin Classloaders

![Plugin classloader importing from the project classloader](../../../resources/images/pluginClassRealm.png)

Each plugin that is not marked as a build extension has its own classloader, which imports the project classloader.

Plugins marked with `<extensions>true</extensions>` use the build extension classloader instead of the plugin classloader.

Maven wires plugin classloaders differently depending on whether the project uses build extensions:

- **Without build extensions**: Maven creates a single classloader for each plugin, identified by `groupId:artifactId:version`, and imports the API packages from the Maven API classloader. Maven creates one and only one classloader for each unique plugin+dependencies combination.

- **With build extensions**: Maven wires plugin classloaders to project classloaders. This gives plugin code access to both the Maven API packages and the packages that the project's build extensions export. Maven creates one and only one classloader for each unique plugin+dependencies+build-extensions combination.

All plugin classloaders use the ClassWorlds bootstrap classloader as their parent. This provides a relatively clean and consistent plugin classpath, while still giving plugins access to `-javaagent` classes. See [MNG-4747](https://issues.apache.org/jira/browse/MNG-4747) for background.

Maven wires reporting plugins differently. They are a special case outside the scope of this document.

You can add dependencies to a plugin classloader by declaring them in the plugin's `dependencies` in the [`plugins/plugin`](/ref/current/maven-model/maven.html#class_plugin) section of your project `pom.xml`. The following sample adds `ant-nodeps` to the plugin classloader of the Antrun Plugin and thereby enables additional or optional Ant tasks:

```xml
<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-antrun-plugin</artifactId>
  <version>1.3</version>
  <dependencies>
    <dependency>
      <groupId>org.apache.ant</groupId>
      <artifactId>ant-nodeps</artifactId>
      <version>1.7.1</version>
    </dependency>
  </dependencies>
  ...
</plugin>
```

Plugins can inspect their effective runtime class path through the expressions `${plugin.artifacts}` and `${plugin.artifactMap}`. Maven injects a list or a map, respectively, of the resolved artifacts from the [`PluginDescriptor`](/ref/current/maven-plugin-api/apidocs/org/apache/maven/plugin/descriptor/PluginDescriptor.html).

Note that the plugin classloader contains neither the [dependencies](/ref/current/maven-model/maven.html#class_dependency) of the current project nor its build output. Instead, plugins can query the project's compile, runtime and test class path from the [`MavenProject`](/ref/current/apidocs/org/apache/maven/project/MavenProject.html) in combination with the mojo annotation `requiresDependencyResolution` from the [Mojo API Specification](/developers/mojo-api-specification.html). For instance, a mojo flagged with `@requiresDependencyResolution runtime` can query the runtime class path of the current project and create further classloaders from it.

When Maven executes a build plugin, it sets the thread's context classloader to the plugin classloader.

## Custom Classloaders

Plugins are free to create further classloaders. For example, a plugin might want to create a classloader that combines the plugin class path and the project class path.

It is important to understand that the plugin classloader cannot load classes from any of those custom classloaders. Some factory patterns require that. Here you must add the classes to the plugin classloader as shown above.

## Exported Artifacts and Packages

Maven Core, core extensions, and build extensions use a `META-INF/maven/extension.xml` descriptor to declare the API packages and artifacts that their classloader exports.

Exporting a package or an artifact makes its classes visible outside the classloader that holds them. Maven Core and core extensions export to plugins through the [API Classloader](#API_Classloader). Build extensions export to the plugins of the projects that use them through the [project classloader](#Project_Classloaders). The descriptor lists exported packages by class name prefix and exported artifacts in `groupId:artifactId` format.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<extension>
  <!--
    | list of exported classname prefixes.
    -->
  <exportedPackages>
    <exportedPackage>org.something.myextension</exportedPackage>
  </exportedPackages>

  <!--
    | exported artifacts in groupId:artifactId format
    -->
  <exportedArtifacts>
    <exportedArtifact>org.company:myextension</exportedArtifact>
  </exportedArtifacts>
</extension>
```

Without the descriptor, an extension exports nothing.