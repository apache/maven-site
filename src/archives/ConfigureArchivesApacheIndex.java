///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 17+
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

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Configure Apache Index for documentation archives.
 */
public class ConfigureArchivesApacheIndex {
    private static final String SVN_URL = "https://svn.apache.org/repos/asf/maven/website/components";
    private static final File TARGET = new File("target/components");
    private static final Path SOURCE = Paths.get("src/archives");

    public static void main(String[] args) throws IOException, InterruptedException {
        System.out.println("Preparing archives header and footer in " + TARGET.getAbsolutePath());
        boolean checkout = svnCheckoutOrUpdate(null);

        File[] dirs = TARGET.listFiles(f -> f.isDirectory()
            && (f.getName().endsWith("-archives") || f.getName().equals("ref")));
        if (dirs == null) {
            throw new IOException("unable to list " + TARGET);
        }
        Arrays.sort(dirs);

        for (File dir : dirs) {
            if (checkout) {
                svnCheckoutOrUpdate(dir.getName());
            }
        }

        System.out.println("Updating header and footer in " + TARGET.getAbsolutePath());
        for (File dir : dirs) {
            updateArchives(dir.getName());
        }

        runSvn(TARGET, Arrays.asList("svn", "status"));
    }

    private static void updateArchives(String path) throws IOException, InterruptedException {
        Path target = new File(TARGET, path).toPath();

        Files.copy(SOURCE.resolve("README.html"), target.resolve("README.html"), StandardCopyOption.REPLACE_EXISTING);

        String name = path.replace("-archives", "");
        String component = Arrays.stream(name.split("-"))
            .map(s -> s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1))
            .collect(Collectors.joining(" "));
        String title = component;
        String urlCurrent = '/' + name + '/';
        String urlArchives = path;
        if ("ref".equals(name)) {
            component = "Maven";
            title = "Maven Reference";
            urlCurrent = "/docs/history.html";
        } else if (name.startsWith("doxia")) {
            urlCurrent = "/doxia" + urlCurrent;
            urlArchives = "doxia/" + urlArchives;
        } else if ("jxr".equals(name)) {
            component = "JXR";
            title = component;
        } else if ("scm".equals(name)) {
            component = "SCM";
            title = component;
        } else if (!component.startsWith("Maven") && !component.startsWith("Apache")) {
            component = "Maven " + component;
            title = component;
        }

        String header = Files.readString(SOURCE.resolve("HEADER.html"), StandardCharsets.UTF_8);
        header = header.replace("PATH", path);
        header = header.replace("COMPONENT", component);
        header = header.replace("TITLE", title);
        header = header.replace("URL_CURRENT", urlCurrent);
        header = header.replace("URL_ARCHIVES", urlArchives);
        Files.writeString(target.resolve("HEADER.html"), header, StandardCharsets.UTF_8);
    }

    private static boolean svnCheckoutOrUpdate(String path) throws IOException, InterruptedException {
        boolean checkout = false;
        String svnUrl;
        File target;
        if (path == null) {
            target = TARGET;
            svnUrl = SVN_URL;
        } else {
            target = new File(TARGET, path);
            svnUrl = SVN_URL + '/' + path;
        }
        File workDir = target.getParentFile();

        List<String> command = new ArrayList<>();
        command.add("svn");
        if (new File(target, ".svn").isDirectory()) {
            workDir = target;
            command.add("update");
        } else {
            checkout = true;
            command.add("checkout");
            command.add(svnUrl);
            command.add("--depth");
            command.add((path == null) ? "immediates" : "files");
        }

        runSvn(workDir, command);
        return checkout;
    }

    private static void runSvn(File workDir, List<String> command) throws IOException, InterruptedException {
        System.out.println("> " + String.join(" ", command) + " (in " + workDir + ")");

        Process process = new ProcessBuilder(command).directory(workDir).inheritIO().start();
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new IOException("svn command failed with exit code " + exitCode + ": " + String.join(" ", command));
        }
    }
}
