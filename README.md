[![GitHub license](https://img.shields.io/github/license/aprey10/open-poker)](https://github.com/aprey10/open-poker/blob/main/LICENSE)

<p align="center">
    <img src="https://user-images.githubusercontent.com/4034723/104251770-71453a80-543e-11eb-8a7b-9bb0bebbb0f9.png"><br/>
    Jira plugin which adds simple and handy Planning (Scrum) Poker to the Issue View page.
</p>

### Jira 11 development

This branch targets Jira Data Center 11.0.1, Java 21 and Atlassian Plugin SDK 9.9.1.
Run `atlas-mvn test` to run the unit tests and `atlas-package` to build the plugin.
The plugin key and Active Objects entity names are retained from the previous release
to support existing installations; verify upgrades on a backup before deployment.

The Jira 11 migration is not yet validated in a running Jira instance or a
multi-node cluster. Do not deploy it to production until those checks and a
security review have been completed. The bundled Chart.js 2.9.4 also remains to
be upgraded and validated.

Poker requests use the signed-in Jira user and require permission to view the
issue. Only the moderator can stop an active session; issue viewers may vote,
terminate a session, or apply an estimate. Updating Story Points additionally
requires Jira's issue-update validation. Forms use Jira XSRF tokens.

### Dependency vulnerability scanning

OWASP Dependency-Check runs during Maven's `verify` phase and fails the build
for findings with a CVSS score of 7 or higher. To export the NVD key from the
ignored `.env` file and run the scan without leaving the key in your shell:

```sh
(set -a; . ./.env && set +a && atlas-mvn verify)
```

Only source a trusted `.env` file: it is executed as shell code. Alternatively,
set `NVD_API_KEY` in the environment, for example using your CI secret manager.
Do not run Maven in debug mode (`-X`), as it can expose the key in logs.
The first NVD download can take considerable time. The HTML report is written
to `target/dependency-check-report.html`. The scanner downloads vulnerability
data and may query external services using dependency identifiers; review your
organization's network and privacy requirements before running it.

The scan includes runtime dependencies and resources, but excludes Jira-provided
and other provided-scope dependencies, as well as test-scoped Maven dependencies.
For a separate scan that includes those dependencies, run:

```sh
(set -a; . ./.env && set +a && atlas-mvn -Pfull-dependency-scan dependency-check:check)
```

The full scan writes `target/dependency-check-full/dependency-check-report.html`
and also fails on CVSS 7 or higher. Provided dependencies are resolved for the
build and may not match the libraries in the deployed Jira installation; assess
the installation separately. Some dependencies contain .NET assemblies; their
analysis requires a .NET 8 runtime or SDK. Review analyzer errors and warnings
for incomplete coverage and findings for false positives. A listed file without
an identified package or version, such as the bundled Chart.js in the current
report, has not necessarily been checked against the correct advisories.
`atlas-package` alone does not run the `verify` phase.

[![Demo](https://img.youtube.com/vi/61iEyZg8JZw/maxresdefault.jpg)](https://youtu.be/x3JumyxaRho)

### Donation

Open Poker is Free Software, and it's available free of charge.
Your donation, which is purely optional, supports the development.

[![paypal](https://www.paypalobjects.com/en_US/i/btn/btn_donateCC_LG.gif)](https://www.paypal.com/donate?business=5WSH9UURWWAN4&no_recurring=1&item_name=Open+Poker+plugin+support&currency_code=USD)

### Actions description

**Start Estimation** - starts a new estimation session for the current jira issue. The jira issue can have only one estimation session in progress.

**Vote** - submit an estimate. The user can estimate only once during the session.

**Stop Estimation** - stops active estimation. Only the user that started estimation can stop it.

**Re-estimate** - starts a new estimation session.

**Apply** - applies final estimate and populates 'Story Points' field (if it's present and final estimate is numeric)

**Terminate estimation** - terminates estimation session.

### Supported estimation scales

**Planning Cards** - Classic planning poker sequence: 0, 1, 2, 3, 5, 8, 13, 20, 40, 100, ?, Coffee, Infinite.

**Fibonacci** - Fibonacci sequence: 1, 2, 3, 5, 8, 13, 21, ?, Coffee, Infinite.

**Linear** - Increments in a fixed value (1): 1, 2, 3,... 12

**T-shirt size** - XS, S, M, L, XL, XXL, XXXL

**Fist To Five** - Fist, 1, 2, 3, 4, 5

### Supported configuration

It's possible to define the jira projects, where Open Poker would be rendered on the issue view.
In order to do that jira admin user should go to Jira Administration -> Manage Apps -> Find Open Poker on the left side menu -> Open configuration
Please choose desired projects and press 'Save'. If no projects are chosen Open Poker would be available for each project by default.

### Data security and privacy statement

This plugin doesn't store or use any customer data.
