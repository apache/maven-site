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
# Compact Dependency Declarations with the `id` Attribute (Maven 4.2.0)

Maven 4.2.0 introduces an `id` attribute for `<dependency>` and `<exclusion>` elements that lets you declare
the full dependency coordinate on a single line, replacing the verbose multi-element form.

This feature requires **model version 4.2.0** (`<modelVersion>4.2.0</modelVersion>`).

<!-- MACRO{toc|fromDepth=2|toDepth=3} -->

## Overview

Before Maven 4.2.0, every dependency required at least two or three child elements:

```xml
<dependency>
    <groupId>org.junit.jupiter</groupId>
    <artifactId>junit-jupiter</artifactId>
    <version>5.11.0</version>
    <scope>test</scope>
</dependency>
```

With the new `id` attribute (Maven 4.2.0+), this collapses to:

```xml
<dependency id="org.junit.jupiter:junit-jupiter:5.11.0" scope="test"/>
```

The feature is entirely **opt-in** — existing multi-element declarations continue to work unchanged.

## Coordinate Format

The `id` attribute uses the standard Maven coordinate format:

```
groupId:artifactId[:type[:classifier]:version]
```

| Segments | Format | Example |
|----------|--------|---------|
| 2 | `groupId:artifactId` | `:my-lib` or `com.example:my-lib` |
| 3 | `groupId:artifactId:version` | `com.example:my-lib:1.0.0` |
| 4 | `groupId:artifactId:type:version` | `com.example:my-lib:pom:1.0.0` |
| 5 | `groupId:artifactId:type:classifier:version` | `com.example:my-lib:jar:sources:1.0.0` |

The position of each field is **fixed**. A 4-part id always means `g:a:type:version` — not `g:a:classifier:version`.
To specify a classifier you must also specify the type (5-part form).

**This is the same coordinate convention used by the
[Maven Enforcer Plugin's banned dependencies rule](https://maven.apache.org/enforcer/enforcer-rules/bannedDependencies.html).**

## Basic Usage

### Standard Dependency

```xml
<dependency id="com.google.guava:guava:32.1.3-jre"/>
```

Equivalent to:

```xml
<dependency>
    <groupId>com.google.guava</groupId>
    <artifactId>guava</artifactId>
    <version>32.1.3-jre</version>
</dependency>
```

### With Scope

Scope and other fields that are not encoded in the `id` are still specified as separate attributes or child elements:

```xml
<dependency id="org.junit.jupiter:junit-jupiter:5.11.0" scope="test"/>
```

**Note**: There is no `@scope` shorthand in the `id` attribute. Scope is always a separate attribute or child element.

### Non-Default Type

```xml
<dependency id="org.springframework.boot:spring-boot-dependencies:3.2.0:pom" scope="import"/>
```

Equivalent to:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-dependencies</artifactId>
    <version>3.2.0</version>
    <type>pom</type>
    <scope>import</scope>
</dependency>
```

### With Classifier

Use the 5-part form to include a classifier (type must also be specified):

```xml
<dependency id="com.example:my-lib:jar:sources:1.0.0" scope="provided"/>
```

### Mixed: `id` with Additional Child Elements

The `id` attribute may coexist with child elements that are **not** encoded in the `id`:

```xml
<!-- scope, optional, exclusions, systemPath are always set as child elements -->
<dependency id="com.example:my-lib:1.0.0">
    <scope>test</scope>
    <optional>true</optional>
    <exclusions>
        <exclusion id="org.unwanted:artifact"/>
    </exclusions>
</dependency>
```

However, you **cannot** specify the same field both in `id` and as a child element.
For example, if the `id` encodes a groupId, you cannot also have a `<groupId>` child element.
Maven will report a validation error.

**Exception**: `<type>jar</type>` is treated as the default value and can coexist with an `id`
that encodes a different type — the `id` wins in that case.

## Managed Versions (Omitting the Version)

When a dependency's version is managed by `<dependencyManagement>`, you can omit the version segment entirely:

```xml
<!-- Version is provided by dependencyManagement -->
<dependency id="org.junit.jupiter:junit-jupiter" scope="test"/>
```

You can also leave a trailing colon to make the omission explicit:

```xml
<dependency id="org.junit.jupiter:junit-jupiter:" scope="test"/>
```

Both forms are equivalent.

## Omitting groupId (Inherited from dependencyManagement)

For dependencies whose groupId is defined in `<dependencyManagement>`, you can omit the groupId
by leaving the first segment empty:

```xml
<dependency id=":junit-jupiter:5.11.0" scope="test"/>
```

The leading colon is required when the groupId is omitted so that Maven can distinguish the two-segment
`:artifactId` form from the `groupId:artifactId` form.

**When groupId is omitted, it must be provided via `<dependencyManagement>` — otherwise Maven reports
a missing-groupId validation error at build time.**

## Exclusions

Exclusions also support the compact `id` attribute:

```xml
<dependency id="com.example:my-lib:1.0.0">
    <exclusions>
        <exclusion id="org.unwanted:transitive-dep"/>
    </exclusions>
</dependency>
```

The exclusion `id` uses the 2-part `groupId:artifactId` format only. Both segments are required
(no inference for exclusions).

## Plugin Dependencies

Plugin-level `<dependencies>` also support the `id` attribute:

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-checkstyle-plugin</artifactId>
    <version>3.6.0</version>
    <dependencies>
        <dependency id="com.puppycrawl.tools:checkstyle:14.5.0"/>
    </dependencies>
</plugin>
```

## Full Example: Before and After

### Before (verbose form)

```xml
<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
        <version>3.2.0</version>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-data-jpa</artifactId>
        <version>3.2.0</version>
    </dependency>
    <dependency>
        <groupId>com.h2database</groupId>
        <artifactId>h2</artifactId>
        <version>2.2.224</version>
        <scope>test</scope>
    </dependency>
    <dependency>
        <groupId>org.junit.jupiter</groupId>
        <artifactId>junit-jupiter</artifactId>
        <version>5.11.0</version>
        <scope>test</scope>
    </dependency>
</dependencies>
```

### After (compact form)

```xml
<dependencies>
    <dependency id="org.springframework.boot:spring-boot-starter-web:3.2.0"/>
    <dependency id="org.springframework.boot:spring-boot-starter-data-jpa:3.2.0"/>
    <dependency id="com.h2database:h2:2.2.224" scope="test"/>
    <dependency id="org.junit.jupiter:junit-jupiter:5.11.0" scope="test"/>
</dependencies>
```

## Using `mvnup` to Migrate Existing POMs

Maven's `mvnup` tool can automatically convert verbose dependency declarations to the compact `id`
attribute format. After upgrading a project to model version 4.2.0:

```bash
mvn mvnup:up
```

This applies the `DependencyIdStrategy`, which collapses eligible dependencies into the compact form
while preserving any fields that cannot be encoded in the `id` (such as `<systemPath>`).

## Validation Rules

Maven enforces the following rules when the `id` attribute is used:

| Rule | Description |
|------|-------------|
| Format | Must be 2–5 colon-separated segments after stripping scope/optional suffixes |
| Field conflicts | Cannot specify the same field in `id` and as a child element (exception: `<type>jar</type>`) |
| Non-empty artifactId | The artifactId segment must not be empty |
| Exclusion format | Must be exactly `groupId:artifactId`; both segments required |
| Mixin format | Must be exactly `groupId:artifactId:version` (3-part); no empty segments |
| Duplicates | Two dependencies with the same management key (g:a:type[:classifier]) are flagged as duplicates, same as without `id` |

## Mixin `gav` Attribute

[Mixin](../mini/guide-mixins.html) elements use a separate `gav` attribute (not `id`) with the
3-part `groupId:artifactId:version` format. All three segments are required; no inference or
empty segments are allowed for mixins.

```xml
<mixins>
    <mixin gav="com.example.mixins:java-mixin:1.0.0"/>
</mixins>
```

## Frequently Asked Questions

**Q: Is this compatible with Maven 3?**  
A: No. The `id` attribute requires `<modelVersion>4.2.0</modelVersion>`, which is only supported
by Maven 4.2.0 and later. Maven 3 will reject the POM.

**Q: Can I mix compact and verbose declarations in the same POM?**  
A: Yes. Each `<dependency>` can independently use either form.

**Q: Why is there no `@scope` shorthand in the `id` string?**  
A: Scope is not part of the Maven coordinate system (it's a build-time concern, not an artifact
identifier). Keeping scope as a separate attribute avoids ambiguity with the `:` segments and
makes the coordinate consistent with how coordinates are used elsewhere (Enforcer, Resolver, etc.).

**Q: What happens with `<systemPath>`?**  
A: `<systemPath>` is a child element that can coexist with the `id` attribute, since systemPath
is not part of the coordinate format. Use `<scope>system</scope>` as a child element alongside `id`:

```xml
<dependency id="com.example:tool:1.0.0">
    <scope>system</scope>
    <systemPath>${java.home}/lib/tool.jar</systemPath>
</dependency>
```

**Q: Does the 4-part format encode type or classifier at position 2?**  
A: Position 2 (zero-indexed) in a 4-part id is always **type**, never classifier.
To encode a classifier you need 5 parts: `g:a:type:classifier:version`.

## Related

- [Introduction to the Dependency Mechanism](../introduction/introduction-to-dependency-mechanism.html)
- [Introduction to Optional and Exclusion Dependencies](../introduction/introduction-to-optional-and-excludes-dependencies.html)
- [Maven Mixins](../mini/guide-mixins.html)
- [POM Reference — Dependencies](../../pom.html#dependencies)
