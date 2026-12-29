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

# Working on maven-site

## Security

Report suspected vulnerabilities privately through the [ASF security process](https://www.apache.org/security/).

## Regression checks

Check the rendered page and follow its relative links from the published directory layout.

Use [src/test](src/test/) for regression coverage.
Include the failing input, expected result and Maven and JDK versions in bug reports.
