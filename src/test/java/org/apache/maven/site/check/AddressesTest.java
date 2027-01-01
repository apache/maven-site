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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AddressesTest {
    @TempDir
    Path site;

    /** Writes about.html with an anchor, and the given root .htaccess; returns the number of broken addresses. */
    private int broken(String htaccess, String address, String... anchors) throws IOException {
        Files.writeString(
                site.resolve("about.html"),
                "<html><body><main><h2 id=\"Using_the_release_Option\">"
                        + "Using the release option</h2></main></body></html>");
        Files.writeString(site.resolve(".htaccess"), htaccess + "\n");
        return new Addresses(site).check(Map.of(address, Set.of(anchors)));
    }

    @Test
    void redirectToAnErrorStatusBreaksTheAddress() throws IOException {
        assertEquals(1, broken("Redirect 404 /about.html", "/about.html"));
    }

    @Test
    void redirectGoneRetiresTheAddress() throws IOException {
        assertEquals(0, broken("Redirect gone /old.html", "/old.html"));
    }

    @Test
    void percentEncodedRedirectAnchorMatchesTheDecodedId() throws IOException {
        assertEquals(0, broken("Redirect Permanent /old.html /about.html#Using%5Fthe%5Frelease%5FOption", "/old.html"));
    }

    @Test
    void redirectToThisSiteIsFollowedWhateverTheCaseOfTheHostOrItsDefaultPort() throws IOException {
        assertEquals(1, broken("Redirect Permanent /old.html https://MAVEN.APACHE.ORG/missing.html", "/old.html"));
        assertEquals(1, broken("Redirect Permanent /old.html https://maven.apache.org:443/missing.html", "/old.html"));
        assertEquals(0, broken("Redirect Permanent /old.html https://maven.apache.org:8443/missing.html", "/old.html"));
    }

    @Test
    void quotedArgumentsOfARedirectAreReadAsHttpdReadsThem() throws IOException {
        assertEquals(1, broken("Redirect Permanent \"/about.html\" \"/missing.html\"", "/about.html"));
    }

    @Test
    void percentEncodedRedirectPathIsDecodedAsHttpdDecodesIt() throws IOException {
        assertEquals(0, broken("Redirect Permanent /old.html /%61bout.html", "/old.html"));
    }

    @Test
    void indexPageOfADirectoryIsFollowedThroughItsRedirects() throws IOException {
        Files.createDirectory(site.resolve("new"));
        Files.writeString(site.resolve("new/index.html"), "<html><body><main></main></body></html>");
        assertEquals(
                1,
                broken(
                        "Redirect Permanent /old.html /new/\nRedirect Permanent /new/index.html /missing.html",
                        "/old.html"));
    }

    @Test
    void emptyRedirectAnchorLandsAtTheTopAndDropsTheAnchorsOfTheLink() throws IOException {
        assertEquals(0, broken("Redirect Permanent /old.html /about.html#", "/old.html", "Dropped"));
    }
}
