<!--
Licensed to the Apache Software Foundation (ASF) under one or more
contributor license agreements.  See the NOTICE file distributed with
this work for additional information regarding copyright ownership.
The ASF licenses this file to You under the Apache License, Version 2.0
(the "License"); you may not use this file except in compliance with
the License.  You may obtain a copy of the License at

    https://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
-->

# Contributing to Apache Roller®

Roller is built by volunteers, and anybody can help. We welcome code, fixes,
tests, documentation, themes, bug reports and feature ideas.

## Talk to us

| Where | Use it for |
|---|---|
| [dev@roller.apache.org](https://lists.apache.org/list.html?dev@roller.apache.org) | Development questions, proposals, release votes. Subscribe: `dev-subscribe@roller.apache.org` |
| [user@roller.apache.org](https://lists.apache.org/list.html?user@roller.apache.org) | Installing, configuring and using Roller. Subscribe: `user-subscribe@roller.apache.org` |
| [commits@roller.apache.org](https://lists.apache.org/list.html?commits@roller.apache.org) | Automated commit and pull-request notifications |
| [JIRA (ROL)](https://issues.apache.org/jira/browse/ROL) | Bug reports and feature requests |
| `#roller` on [the ASF Slack](https://the-asf.slack.com/) | Informal chat |

When you ask for help, say which Roller version, Java version, servlet
container, database and operating system you use.

**Security issues:** do not use any of the channels above. Follow
[SECURITY.md](SECURITY.md) and report privately to security@apache.org.

## Make a change

1. Fork <https://github.com/apache/roller> and create a branch.
2. Build and test as described in the [README](README.md): `mvn install` runs
   the unit tests; the browser tests are in [it-playwright](it-playwright/README.md).
3. Open a pull request.
   * New work targets `master` (Roller 7, Java 21 or later).
   * Fixes for the Roller 6.1 maintenance line target `roller-6.1.x` (Java 11).
4. CI runs the build and browser tests on every pull request. A committer
   reviews and merges it.

For a large change, discuss it on dev@ or open a JIRA issue first. Add tests
that show the change works.

## Licensing

All contributions are made under the [Apache License 2.0](LICENSE). Do not add
code or dependencies under licenses that the ASF does not allow, such as GPL
or LGPL; see the [ASF third-party license policy](https://www.apache.org/legal/resolved.html).

For a large contribution we ask you to file an
[Individual Contributor License Agreement](https://www.apache.org/licenses/contributor-agreements.html#clas)
(ICLA). You file it once, and it covers all Apache projects.

## Becoming a committer

Committers are contributors whom the Project Management Committee (PMC) has
invited after a record of good work and good collaboration. There is no
application; keep contributing and taking part on dev@.

## More for developers

| Topic | Where |
|---|---|
| Install, user, template and AtomPub guides | [docs/](docs/README.md) |
| Security model: who Roller trusts and what counts as a vulnerability | [docs/security-model.md](docs/security-model.md) |
| How a release is made (SVN for 6.1.x, ATR for 7.x) | [skills/roller-release](skills/roller-release/SKILL.md) |
| Quarterly board reports | [skills/roller-board-report](skills/roller-board-report/SKILL.md) and [whimsy](https://whimsy.apache.org/board/minutes/Roller.html) |
| Project website source | <https://github.com/apache/roller-website> |
| Older notes, proposals and history (Roller 3–5) | [Roller wiki](https://cwiki.apache.org/confluence/display/ROLLER) (archive; not maintained) |
