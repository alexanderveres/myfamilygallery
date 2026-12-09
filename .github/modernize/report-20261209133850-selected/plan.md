# Modernization Plan: Selected Assessment Findings

**Project**: MyFamilyGallery

## Technical Framework

- **Language**: Java 21 (target: Java 25)
- **Framework**: Spring Boot 3.4.1 (target: Spring Boot 4.2.0)
- **Build Tool**: Maven
- **Database**: None identified in the project
- **Key Dependencies**: Spring Boot Web; metadata-extractor 2.19.0
- **Frontend**: Vue

## Overview

This plan addresses the selected findings from assessment report
`report-20261209133850`: upgrade the Java runtime and Spring Boot framework,
and make the Java application container-ready. Cloud deployment and
infrastructure provisioning are not part of the selected scope.

The selected Default Encoding finding was rechecked against the current Java
sources. The inspected reader and writer paths explicitly use UTF-8, so no
encoding-change task is planned.

The modernization sequence records a pre-change behavior baseline, applies the
approved runtime and framework targets, validates the affected application
behavior, checks dependencies for CVEs, and prepares a container image build.

## Migration Impact Summary

| Application | Original Service | New Azure Service | Authentication | Comments |
|---|---|---|---|---|
| MyFamilyGallery | Java 21 | Java 25 | N/A | Selected runtime upgrade |
| MyFamilyGallery | Spring Boot 3.4.1 | Spring Boot 4.2.0 | N/A | Selected framework upgrade |
| MyFamilyGallery | Java application | Container image | N/A | Container readiness only; no deployment target selected |

## Execution Readiness

**Status**: Ready

**Blocking decisions**:
- None. The exact Java and Spring Boot targets are approved, recorded here,
  and included in the affected tasks in `.metadata/tasks.json`.

## Open Questions & Questionnaire

- [x] Q: Which exact Java target version should the plan use? → A: Java 25
- [x] Q: Which exact Spring Boot target version should the plan use? → A: Spring Boot 4.2.0
- [x] Q: Should infrastructure be provisioned? → A: No; no infrastructure provisioning, code modernization only.
- [x] Q: Should integration testing be included? → A: Yes; use the documented Mock mode default because no test infrastructure was provided.
- [x] Q: Should security/CVE remediation be included? → A: Yes; included as the plan's required security task.
- [ ] Azure deployment target — not selected; deployment is outside the requested scope.

## Task Status

| Task | Status | Summary |
|---|---|---|
| `003-setup-baseline` | success | Frozen baseline captured from a temporary snapshot of `src`: 12 behavior cases plus representative test data under `src/test/test-cases/`. |
