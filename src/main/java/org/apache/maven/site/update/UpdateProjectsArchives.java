/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.maven.site.update;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.apache.maven.artifact.versioning.ComparableVersion;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * Updater for projects .md files based on archives discovery from
 * https://svn.apache.org/repos/asf/maven/website/components
 */
public class UpdateProjectsArchives {
    private static final Pattern VERSION_START = Pattern.compile("-\\d");

    /** wrongly named archives to ignore */
    private static final Set<String> IGNORED = Set.of("resolve");

    private static final Path TEMPLATE = Path.of("src/main/java/org/apache/maven/site/update/project-history.md");

    private static final Pattern TITLE_PATTERN =
            Pattern.compile("^# <img [^>]*/> (.*) Documentation History$", Pattern.MULTILINE);

    private static final Pattern ARCHIVES_PATTERN =
            Pattern.compile("see also direct \\[archives directory\\]\\(([^)]*)\\)");

    private static final Pattern CURRENT_PATTERN = Pattern.compile("\\*\\*\\[current\\]\\(([^)]*)\\)\\*\\*");

    private static final String SVN_URL = "https://svn.apache.org/repos/asf/maven/website/components";

    public static void main(String[] args) throws IOException {
        Document doc = Jsoup.connect(SVN_URL + '/').get();

        for (Element link : doc.select("a[href$=-archives/]")) {
            String href = link.attr("href");
            String component = href.substring(0, href.length() - "-archives/".length());
            processArchives(component, link.absUrl("href"));
        }
    }

    private static Map<String, List<String>> processArchives(String component, String archivesUrl) throws IOException {
        System.out.println("- " + component + " = " + archivesUrl);
        Document doc = Jsoup.connect(archivesUrl).get();

        List<String> names = doc.select("a[href]").stream()
                .map(link -> link.attr("href"))
                .filter(href -> !href.startsWith("..") && !href.endsWith(".html"))
                .map(href -> href.endsWith("/") ? href.substring(0, href.length() - 1) : href)
                .collect(Collectors.toList());
        Collections.sort(names);

        Map<String, List<String>> archives = new LinkedHashMap<>();
        boolean unprefixed = false;
        String current = null;
        List<String> versions = null;
        for (String name : names) {
            int latest = name.indexOf("-LATEST");
            if (name.startsWith("LATEST") || Character.isDigit(name.charAt(0))) {
                // archives directly versioned, without component prefix: component is the group
                // like https://svn.apache.org/repos/asf/maven/website/components/plugin-testing-archives/
                current = component;
                unprefixed = true;
                versions = archives.computeIfAbsent(current, k -> new ArrayList<>());
                versions.add(name);
            } else if (latest > 0) {
                current = name.substring(0, latest);
                versions = archives.computeIfAbsent(current, k -> new ArrayList<>());
                versions.add(name.substring(latest + 1));
            } else if (current != null && name.matches(Pattern.quote(current) + "-\\d.*")) {
                // version must follow component name: resolver-ant-tasks-1.0 is not resolver version ant-tasks-1.0
                versions.add(name.substring(current.length() + 1));
            } else {
                Matcher m = VERSION_START.matcher(name);
                if (m.find() && !IGNORED.contains(name.substring(0, m.start()))) {
                    current = name.substring(0, m.start());
                    versions = archives.computeIfAbsent(current, k -> new ArrayList<>());
                    versions.add(name.substring(m.start() + 1));
                } else {
                    System.out.println("    ignoring " + name + " (no component-version pattern)");
                }
            }
        }

        archives.values().forEach(UpdateProjectsArchives::sortVersions);
        for (Map.Entry<String, List<String>> entry : archives.entrySet()) {
            String c = entry.getKey();
            saveProject(component, c, unprefixed && component.equals(c), entry.getValue());
        }
        return archives;
    }

    /**
     * Sort versions in descending order, using Maven artifact version ordering, keeping LATEST* entries first.
     */
    private static void sortVersions(List<String> versions) {
        versions.sort(Comparator.comparing((String v) -> !v.startsWith("LATEST"))
                .thenComparing(
                        v -> v.startsWith("LATEST") ? null : new ComparableVersion(v),
                        Comparator.nullsFirst(Comparator.<ComparableVersion>reverseOrder())));
    }

    /**
     * Create or update the documentation history page of a component.
     *
     * @param group the archives group, i.e. the name of the {@code <group>-archives} directory
     * @param component the component
     * @param unprefixed {@code true} if archive directories are only the version, without {@code <component>-} prefix
     * @param versions the versions, sorted
     */
    private static void saveProject(String group, String component, boolean unprefixed, List<String> versions)
            throws IOException {
        Path md = Path.of("content", "markdown");
        String urlPrefix = "/";
        if (component.startsWith("doxia")) {
            md = md.resolve("doxia");
            urlPrefix = "/doxia/";
        }
        // resolver-ant-tasks is archived in resolver-archives but published at
        // https://maven.apache.org/resolver-ant-tasks/
        boolean inGroup = !group.equals(component) && !"resolver-ant-tasks".equals(component);
        if (inGroup) {
            md = md.resolve(group);
        }
        if ("scm".equals(component)) {
            // conflict between https://maven.apache.org/scm/ and site's report https://maven.apache.org/scm.html
            md = md.resolve("maven-scm.md");
        } else {
            md = md.resolve(component + ".md");
        }
        boolean exists = Files.isRegularFile(md);
        System.out.println("      " + md + " (" + (exists ? "update" : "new") + "): " + versions);

        // default values
        String componentName = defaultComponentName(component);
        String archives = urlPrefix + group + "-archives/";
        String current = urlPrefix + (inGroup ? group + '/' : "") + component + '/';

        if (exists) {
            String content = Files.readString(md);
            if (!content.contains("Documentation History")) {
                System.out.println("      WARNING: " + md + " is not a documentation history page, skipping");
                return;
            }
            componentName = extract(TITLE_PATTERN, content, componentName);
            archives = extract(ARCHIVES_PATTERN, content, archives);
            current = extract(CURRENT_PATTERN, content, current);
        }

        if (versions.stream().noneMatch(v -> v.startsWith("LATEST")) && !componentName.endsWith(" (RETIRED)")) {
            // no LATEST archive: component is retired
            componentName += " (RETIRED)";
        }

        String dirPrefix = archives + (unprefixed ? "" : component + '-');
        StringBuilder history = new StringBuilder();
        List<String> remaining = new ArrayList<>(versions);
        if (remaining.remove("LATEST-4.x")) {
            // 4.x branch first: LATEST-4.x, current-4.x, then 4.* versions
            List<String> v4 = remaining.stream().filter(v -> v.startsWith("4.")).collect(Collectors.toList());
            remaining.removeAll(v4);
            String current4 = current.substring(0, current.length() - 1) + "-4.x/";
            appendHistory(history, dirPrefix, List.of("LATEST-4.x"), "current-4.x", current4, v4);
        }
        // then LATEST* entries, current, and each other archived version
        List<String> latests =
                remaining.stream().filter(v -> v.startsWith("LATEST")).collect(Collectors.toList());
        remaining.removeAll(latests);
        appendHistory(history, dirPrefix, latests, "current", current, remaining);

        String content = Files.readString(TEMPLATE)
                .replace("COMPONENT_NAME", componentName)
                .replace("HISTORY\n", history.toString())
                .replace("ARCHIVES", archives);

        Files.createDirectories(md.getParent());
        Files.writeString(md, content);
    }

    private static void appendHistory(
            StringBuilder history,
            String dirPrefix,
            List<String> latests,
            String currentLabel,
            String current,
            List<String> versions) {
        for (String latest : latests) {
            history.append("- [" + latest + "](" + dirPrefix + latest + "/)\n");
        }
        history.append("- **[" + currentLabel + "](" + current + ")**\n");
        for (String version : versions) {
            history.append("- [" + version + "](" + dirPrefix + version + "/)\n");
        }
    }

    private static String extract(Pattern pattern, String content, String defaultValue) {
        Matcher m = pattern.matcher(content);
        return m.find() ? m.group(1) : defaultValue;
    }

    /**
     * Default component name: capitalize each dash-separated word, like {@code doxia-sitetools -> Doxia Sitetools}.
     */
    private static String defaultComponentName(String component) {
        return Arrays.stream(component.split("-"))
                .map(w -> w.isEmpty() ? w : Character.toUpperCase(w.charAt(0)) + w.substring(1))
                .collect(Collectors.joining(" "));
    }
}
