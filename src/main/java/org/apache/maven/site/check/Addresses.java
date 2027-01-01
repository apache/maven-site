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
package org.apache.maven.site.check;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * Keeps every address the site has published working: each file, and each anchor on a page.
 *
 * <p>The addresses are listed in {@code src/published-addresses.txt}, one file per line, followed by
 * the ids on that page that a link could point at. The list only grows: an address, once
 * published, stays on it.
 *
 * <ul>
 * <li>{@code check <site> <list>} follows every listed address through the {@code .htaccess} files
 *     of the rendered site, as Apache httpd would, and fails when one leads nowhere, or to a page
 *     without the anchor, and says how to fix it: for a page that moved as a whole, which it
 *     recognises by the anchors it took along, it writes the {@code Redirect} line. It also reports
 *     the pages and anchors of the build that are not on the list yet. Runs after
 *     {@code site:site}; see the pom.</li>
 * <li>{@code record <site> <list>} adds the files and anchors of the rendered site to the list, except
 *     a file that a redirect hides and sends nowhere, then checks like {@code check}.</li>
 * </ul>
 *
 * <p>Of {@code .htaccess} it reads {@code Redirect}, {@code RedirectMatch}, {@code RedirectPermanent}
 * and {@code RedirectTemp}. Like mod_alias, the rules of a directory come before those of its
 * parents, and the first rule that matches wins, also over a file that exists. A redirect to a part
 * of maven.apache.org that other builds write is not followed further: the component sites that
 * the {@code components.links} files link in (the plugins, {@code /ref/} and the others), and
 * {@code download.cgi}. An address that a {@code Redirect gone} rule matches was retired on purpose:
 * it is listed, not counted as broken. One that a rule with another status matches, such as
 * {@code Redirect 404}, is broken.
 */
public class Addresses {
    private static final String HOST = "maven.apache.org";
    private static final String HTACCESS = "content/filtered-resources/.htaccess";
    private static final String LIST = "src/published-addresses.txt";
    private static final String HOWTO = "https://maven.apache.org/developers/website/move-a-page.html";
    private static final Pattern ABSOLUTE =
            Pattern.compile("^(https?)://([^/:]+)(?::(\\d+))?(/.*)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern GROUP = Pattern.compile("\\$(\\d)");
    /** An argument of a configuration line: quoted in " or ', in which \ escapes the quote, or bare. */
    private static final Pattern ARGUMENT =
            Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"|'((?:[^'\\\\]|\\\\.)*)'|(\\S+)");

    private static final int MAX_HOPS = 10;
    private static final List<String> HEADER = List.of(
            "# Every address maven.apache.org has published from this repository: a file, and the ids on",
            "# that page a link could point at. The list only grows. `mvn site` checks that each address",
            "# still leads to a page with the id, through the redirects in the .htaccess files.",
            "# Add the addresses of new pages with -Daddresses=record, which keeps these comment lines and",
            "# sorts the rest; see " + HOWTO);

    /** A Redirect or RedirectMatch line. */
    private static final class Rule {
        Pattern regex;
        String prefix;
        String target;
        /** The status the server answers with instead of redirecting: 410 for gone; 0 for a redirect. */
        int status;

        String source;

        /** The address this rule sends path to, or null when it does not match. */
        String apply(String path) {
            if (regex != null) {
                Matcher match = regex.matcher(path);
                if (!match.find()) {
                    return null;
                }
                if (status != 0) {
                    return "";
                }
                Matcher reference = GROUP.matcher(target);
                StringBuilder sb = new StringBuilder();
                while (reference.find()) {
                    int group = Integer.parseInt(reference.group(1));
                    String value = group <= match.groupCount() && match.group(group) != null ? match.group(group) : "";
                    reference.appendReplacement(sb, Matcher.quoteReplacement(value));
                }
                reference.appendTail(sb);
                return sb.toString();
            }
            boolean matches = path.equals(prefix)
                    || path.startsWith(prefix) && (prefix.endsWith("/") || path.charAt(prefix.length()) == '/');
            if (!matches) {
                return null;
            }
            return status != 0 ? "" : target + path.substring(prefix.length());
        }
    }

    /** Where an address ends up. */
    private static final class Outcome {
        String path;
        /** The anchor a redirect sends to; a browser uses it instead of the anchor of the link. */
        String anchor;

        boolean outside;
        boolean gone;
        String problem;
        final List<String> hops = new ArrayList<>();
    }

    private final Path site;
    private final Map<String, List<Rule>> rules = new TreeMap<>();
    /** The parts of the server that other builds write: /plugins/maven-jar-plugin, /ref, ... */
    private final Set<String> outsideRoots = new TreeSet<>();
    /** Every file of the build, with the ids of the content of its page. */
    private final Map<String, Set<String>> published = new TreeMap<>();
    /** The ids of each page of the build, of its frame too, that a link could point at. */
    private final Map<String, Set<String>> allIds = new TreeMap<>();

    Addresses(Path site) throws IOException {
        this.site = site;
        List<Path> files;
        try (Stream<Path> walk = Files.walk(site)) {
            files = walk.filter(Files::isRegularFile).sorted().collect(Collectors.toList());
        }
        for (Path file : files) {
            String name = file.getFileName().toString();
            String dir = "/" + site.relativize(file.getParent()).toString().replace('\\', '/');
            dir = dir.endsWith("/") ? dir : dir + "/";
            if (name.equals(".htaccess")) {
                // the source of the file, for the editor: the root one is filtered, the others are not
                rules.put(dir, parse(file, dir.equals("/") ? HTACCESS : "content/resources" + dir + name));
                continue;
            }
            if (name.equals("components.links")) {
                // the symlinks the build makes in place of these paths, read by Ant as properties
                Properties links = new Properties();
                try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    links.load(in);
                }
                for (String link : links.stringPropertyNames()) {
                    outsideRoots.add(dir + link);
                }
            }
            String path = dir + name;
            Set<String> ids = new TreeSet<>();
            if (name.endsWith(".html")) {
                Document doc = Jsoup.parse(file.toFile(), "UTF-8");
                Element content = doc.selectFirst("main#bodyColumn, main#content, main");
                ids = ids(content != null ? content : doc.body());
                allIds.put(path, ids(doc));
            }
            published.put(path, ids);
        }
        outsideRoots.add("/components");
    }

    private static List<Rule> parse(Path file, String label) throws IOException {
        List<Rule> list = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            List<String> words = arguments(line);
            String directive = words.isEmpty() ? "" : words.get(0).toLowerCase();
            if (words.size() < 2
                    || !(directive.equals("redirect")
                            || directive.equals("redirectmatch")
                            || directive.equals("redirectpermanent")
                            || directive.equals("redirecttemp"))) {
                continue;
            }
            int next = 1;
            Rule rule = new Rule();
            rule.source = label + ": " + line.trim();
            if ((directive.equals("redirect") || directive.equals("redirectmatch"))
                    && words.get(next).matches("(?i)permanent|temp|seeother|gone|\\d{3}")) {
                String status = words.get(next);
                if (status.equalsIgnoreCase("gone")) {
                    rule.status = 410;
                } else if (status.matches("\\d{3}") && !status.startsWith("3")) {
                    // any status but a redirect comes without a target
                    rule.status = Integer.parseInt(status);
                }
                next++;
            }
            if (next >= words.size()) {
                continue;
            }
            if (directive.equals("redirectmatch")) {
                rule.regex = Pattern.compile(words.get(next));
            } else {
                rule.prefix = words.get(next);
            }
            rule.target = next + 1 < words.size() ? words.get(next + 1) : null;
            if (rule.target == null && rule.status == 0) {
                continue;
            }
            list.add(rule);
        }
        return list;
    }

    /** The arguments of a configuration line, as httpd reads them. */
    static List<String> arguments(String line) {
        List<String> arguments = new ArrayList<>();
        Matcher argument = ARGUMENT.matcher(line);
        while (argument.find()) {
            if (argument.group(1) != null) {
                arguments.add(argument.group(1).replace("\\\"", "\""));
            } else if (argument.group(2) != null) {
                arguments.add(argument.group(2).replace("\\'", "'"));
            } else {
                arguments.add(argument.group(3));
            }
        }
        return arguments;
    }

    /** The rules that apply to path: those of its own directory first, then of each parent. */
    private List<Rule> rulesFor(String path) {
        List<Rule> list = new ArrayList<>();
        String dir = path.substring(0, path.lastIndexOf('/') + 1);
        while (true) {
            List<Rule> here = rules.get(dir);
            if (here != null) {
                list.addAll(here);
            }
            if (dir.equals("/")) {
                return list;
            }
            dir = dir.substring(0, dir.lastIndexOf('/', dir.length() - 2) + 1);
        }
    }

    Outcome follow(String path) {
        Outcome outcome = new Outcome();
        boolean indexPage = false;
        while (true) {
            path = normalize(path);
            String next = null;
            Rule matched = null;
            for (Rule rule : rulesFor(path)) {
                next = rule.apply(path);
                if (next != null) {
                    matched = rule;
                    outcome.hops.add(rule.source);
                    break;
                }
            }
            if (next == null) {
                // the server serves a directory by its index page, through the redirects of that page
                String dir = path.endsWith("/") ? path : Files.isDirectory(file(path)) ? path + "/" : null;
                if (dir == null) {
                    break;
                }
                path = dir + "index.html";
                indexPage = true;
                continue;
            }
            indexPage = false;
            if (outcome.hops.size() > MAX_HOPS) {
                outcome.problem = "redirects in a loop";
                return outcome;
            }
            if (matched.status == 410) {
                outcome.gone = true;
                return outcome;
            }
            if (matched.status != 0) {
                outcome.problem = "is answered with HTTP status " + matched.status;
                return outcome;
            }
            // the browser keeps the anchor of the link, unless the redirect gives one of its own
            int hash = next.indexOf('#');
            if (hash >= 0) {
                outcome.anchor = next.substring(hash + 1);
                next = next.substring(0, hash);
            }
            int query = next.indexOf('?');
            if (query >= 0) {
                next = next.substring(0, query);
            }
            Matcher absolute = ABSOLUTE.matcher(next);
            if (absolute.matches()) {
                String port = absolute.group(3);
                String defaultPort = absolute.group(1).equalsIgnoreCase("https") ? "443" : "80";
                if (!absolute.group(2).equalsIgnoreCase(HOST) || port != null && !port.equals(defaultPort)) {
                    outcome.outside = true;
                    outcome.path = next;
                    return outcome;
                }
                next = absolute.group(4) == null ? "/" : absolute.group(4);
            }
            // the server decodes the path it is asked for, but leaves an encoded / alone (AllowEncodedSlashes)
            path = decode(next.replaceAll("(?i)%2F", "%252F"));
        }
        if (indexPage && !Files.exists(file(path))) {
            // the server lists a directory without an index page; a listing has no anchors
            path = path.substring(0, path.length() - "index.html".length());
        }
        outcome.path = path;
        if (!Files.exists(file(path))) {
            if (isOutside(path)) {
                outcome.outside = true;
            } else {
                outcome.problem = outcome.hops.isEmpty()
                        ? "does not exist, and no redirect leads away from it"
                        : "leads to " + path + ", which does not exist";
            }
        } else if (outcome.anchor != null && !hasAnchor(idsOf(path), outcome.anchor)) {
            outcome.problem = "leads to " + path + "#" + outcome.anchor + ", which lacks that anchor";
        }
        return outcome;
    }

    /**
     * The path as the server matches it: repeated slashes merged, as httpd does (MergeSlashes), and
     * the segments . and .. resolved, as the browser does.
     */
    static String normalize(String path) {
        List<String> segments = new ArrayList<>();
        String[] parts = path.split("/+", -1);
        for (int index = 1; index < parts.length; index++) {
            String part = parts[index];
            if (part.equals("..")) {
                if (!segments.isEmpty()) {
                    segments.remove(segments.size() - 1);
                }
            } else if (!part.equals(".")) {
                segments.add(part);
            }
            // a path that ends in . or .. names a directory
            if ((part.equals(".") || part.equals("..")) && index == parts.length - 1) {
                segments.add("");
            }
        }
        return "/" + String.join("/", segments);
    }

    /** True when path is in a part of the server that another build writes, or a download script. */
    private boolean isOutside(String path) {
        if (path.endsWith("/download.cgi")) {
            return true;
        }
        for (String root : outsideRoots) {
            if (path.equals(root) || path.startsWith(root + "/")) {
                return true;
            }
        }
        return false;
    }

    private Path file(String path) {
        return site.resolve(path.substring(1));
    }

    /** The ids of a page of the build that a link could point at, of its frame too; none for other files. */
    private Set<String> idsOf(String path) {
        return allIds.getOrDefault(path, Set.of());
    }

    /**
     * True when a browser finds the anchor of a redirect among ids: an empty anchor is the top of the
     * page, and an anchor that matches no id as it is, is tried again percent-decoded.
     */
    static boolean hasAnchor(Set<String> ids, String anchor) {
        return anchor.isEmpty() || ids.contains(anchor) || ids.contains(decode(anchor));
    }

    /** The text percent-decoded as UTF-8: + stays +, and a malformed escape stays as it is. */
    static String decode(String text) {
        byte[] source = text.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream decoded = new ByteArrayOutputStream();
        for (int index = 0; index < source.length; index++) {
            int high = index + 2 < source.length ? Character.digit(source[index + 1], 16) : -1;
            int low = high >= 0 ? Character.digit(source[index + 2], 16) : -1;
            if (source[index] == '%' && low >= 0) {
                decoded.write(high * 16 + low);
                index += 2;
            } else {
                decoded.write(source[index]);
            }
        }
        return decoded.toString(StandardCharsets.UTF_8);
    }

    /** The ids under root that a link could point at: an id, or the name of an a element. */
    static Set<String> ids(Element root) {
        Set<String> ids = new TreeSet<>();
        if (root == null) {
            return ids;
        }
        for (Element element : root.select("[id], a[name]")) {
            if (element == root) {
                continue;
            }
            ids.add(element.id());
            if (element.tagName().equals("a")) {
                ids.add(element.attr("name"));
            }
        }
        ids.removeIf(id -> id.isEmpty() || id.contains(" "));
        return ids;
    }

    static Map<String, Set<String>> read(Path list) throws IOException {
        Map<String, Set<String>> addresses = new TreeMap<>();
        if (!Files.exists(list)) {
            return addresses;
        }
        for (String line : Files.readAllLines(list, StandardCharsets.UTF_8)) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] words = line.trim().split("\\s+");
            Set<String> ids = addresses.computeIfAbsent(words[0], path -> new TreeSet<>());
            for (int index = 1; index < words.length; index++) {
                ids.add(words[index]);
            }
        }
        return addresses;
    }

    /** Writes the list, sorted, after the comment lines at the top of the file as it was. */
    static void write(Path list, Map<String, Set<String>> addresses) throws IOException {
        List<String> lines = new ArrayList<>();
        if (Files.exists(list)) {
            for (String line : Files.readAllLines(list, StandardCharsets.UTF_8)) {
                if (!line.startsWith("#")) {
                    break;
                }
                lines.add(line);
            }
        }
        if (lines.isEmpty()) {
            lines.addAll(HEADER);
        }
        addresses.forEach((path, ids) -> lines.add(ids.isEmpty() ? path : path + " " + String.join(" ", ids)));
        Files.write(list, lines, StandardCharsets.UTF_8);
    }

    /**
     * Adds the files and anchors of the build to the list. A file that a redirect hides and sends
     * nowhere was never reachable at its address, and is left out.
     */
    int record(Map<String, Set<String>> known, Path list) throws IOException {
        int before = known.size();
        List<String> unreachable = new ArrayList<>();
        for (Map.Entry<String, Set<String>> page : published.entrySet()) {
            if (!known.containsKey(page.getKey()) && follow(page.getKey()).problem != null) {
                unreachable.add(page.getKey());
                continue;
            }
            known.computeIfAbsent(page.getKey(), path -> new TreeSet<>()).addAll(page.getValue());
        }
        write(list, known);
        System.out.printf("Addresses: %d new, %d listed%n", known.size() - before, known.size());
        if (!unreachable.isEmpty()) {
            System.out.println("Not listed, because a redirect sends them nowhere: " + String.join(" ", unreachable));
        }
        return known.size() - before;
    }

    /**
     * The page of this build that a missing page most likely moved to: the one that has the most of
     * its anchors, at least half of them, and is served at its own address. A page that moves keeps
     * the ids of its headings. Null when no page qualifies, or two qualify equally.
     */
    String movedTo(String from, Set<String> ids) {
        String best = null;
        int most = 0;
        boolean tie = false;
        for (Map.Entry<String, Set<String>> page : published.entrySet()) {
            if (page.getKey().equals(from) || !follow(page.getKey()).hops.isEmpty()) {
                continue;
            }
            int shared = 0;
            for (String id : ids) {
                if (page.getValue().contains(id)) {
                    shared++;
                }
            }
            if (shared > most) {
                best = page.getKey();
                most = shared;
                tie = false;
            } else if (shared == most && shared > 0) {
                tie = true;
            }
        }
        return best != null && !tie && most * 2 >= ids.size() ? best : null;
    }

    private static String count(int number, String one, String more) {
        return number + " " + (number == 1 ? one : more);
    }

    int check(Map<String, Set<String>> addresses) {
        List<String> problems = new ArrayList<>();
        int redirected = 0;
        int outside = 0;
        List<String> retired = new ArrayList<>();
        String firstAnchor = null;
        for (Map.Entry<String, Set<String>> address : addresses.entrySet()) {
            Outcome outcome = follow(address.getKey());
            if (outcome.problem != null) {
                String problem = address.getKey() + " " + outcome.problem
                        + (outcome.hops.isEmpty()
                                ? ""
                                : " (" + String.join(" > ", new LinkedHashSet<>(outcome.hops)) + ")");
                boolean missingPage = outcome.path != null && !Files.exists(file(outcome.path));
                String to = address.getValue().isEmpty() || !missingPage
                        ? null
                        : movedTo(address.getKey(), address.getValue());
                if (to != null) {
                    Set<String> there = new TreeSet<>(address.getValue());
                    there.retainAll(published.get(to));
                    problem += String.format(
                            "%n      it moved to %s, which has %d of its %d anchors",
                            to, there.size(), address.getValue().size());
                    String line = "Redirect Permanent " + address.getKey() + " " + to;
                    if (outcome.hops.isEmpty()) {
                        problem += String.format(":%n      %s", line);
                    } else {
                        // the first rule that matches wins: a new line after it would never apply
                        problem += String.format(
                                "; put this line before the rule that catches it now, %s:%n      %s",
                                outcome.hops.get(0), line);
                    }
                }
                problems.add(problem);
                continue;
            }
            if (outcome.gone) {
                retired.add(address.getKey());
                continue;
            }
            if (!outcome.hops.isEmpty()) {
                redirected++;
            }
            if (outcome.outside) {
                outside++;
                continue;
            }
            // a redirect with an anchor of its own sends every link to that anchor; follow() checked it.
            // A file that is not a page, or a directory listing, has no anchors.
            if (!address.getValue().isEmpty() && outcome.anchor == null) {
                Set<String> missing = new LinkedHashSet<>(address.getValue());
                missing.removeAll(idsOf(outcome.path));
                if (!missing.isEmpty()) {
                    if (firstAnchor == null) {
                        firstAnchor = missing.iterator().next();
                    }
                    problems.add(address.getKey() + (outcome.path.equals(address.getKey()) ? "" : " > " + outcome.path)
                            + " lacks #" + String.join(" #", missing));
                }
            }
        }
        System.out.printf(
                "Addresses: %d published, %d redirected, %d to sites outside this build, %d retired, %d broken%n",
                addresses.size(), redirected, outside, retired.size(), problems.size());
        if (!retired.isEmpty()) {
            System.out.println("Retired on purpose, with Redirect gone: " + String.join(" ", retired));
        }
        problems.forEach(problem -> System.out.println("  " + problem));
        if (!problems.isEmpty()) {
            System.out.println("To fix a broken address, do one of these:");
            System.out.println("  - redirect it to its new place: Redirect Permanent <old> <new> in " + HTACCESS);
            System.out.println("  - put a dropped anchor back above the section that holds its content: <a id=\""
                    + (firstAnchor != null ? firstAnchor : "...") + "\"></a>");
            System.out.println("  - retire it on purpose: Redirect gone <old>, or delete the anchor from " + LIST);
            System.out.println("See " + HOWTO);
        }
        int newAddresses = 0;
        int newAnchors = 0;
        for (Map.Entry<String, Set<String>> page : published.entrySet()) {
            Set<String> known = addresses.get(page.getKey());
            if (known == null) {
                // as record does, leave out a file that a redirect hides and sends nowhere
                if (follow(page.getKey()).problem == null) {
                    newAddresses++;
                }
            } else {
                newAnchors += (int) page.getValue().stream()
                        .filter(id -> !known.contains(id))
                        .count();
            }
        }
        if (newAddresses + newAnchors > 0) {
            System.out.printf(
                    "Not on the list yet: %s and %s; add them with: mvn clean site -Daddresses=record%n",
                    count(newAddresses, "address", "addresses"), count(newAnchors, "anchor", "anchors"));
        }
        return problems.size();
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 3) {
            System.err.println("Usage: Addresses check|record <site> <list>");
            System.exit(2);
        }
        Addresses addresses = new Addresses(Paths.get(args[1]));
        Path list = Paths.get(args[2]);
        Map<String, Set<String>> known = read(list);
        switch (args[0]) {
            case "record":
                addresses.record(known, list);
                if (addresses.check(known) > 0) {
                    System.exit(1);
                }
                break;
            case "check":
                if (known.isEmpty()) {
                    System.out.println("Addresses: " + list + " is missing or lists no address, so there is"
                            + " nothing to check against; create it with: mvn clean site -Daddresses=record");
                    System.exit(1);
                }
                if (addresses.check(known) > 0) {
                    System.exit(1);
                }
                break;
            default:
                System.err.println("Unknown mode " + args[0]);
                System.exit(2);
        }
    }
}
