---
phase: 01-persistence-foundation
plan: 06
subsystem: deploy
tags: [vite, react, frontend-maven-plugin, docker, graalvm, vitest, playwright]

requires: [01-01 pom + build scripts]
provides:
  - mock-board-ui Vite 8 + React 19 + TS 6 skeleton
  - frontend-maven-plugin 2.0.1 (prepare-package only) → static/ in single jar
  - Dockerfile (GraalVM JDK 21 multi-stage) + .dockerignore
  - Vitest smoke + Playwright config scaffold (D-07)

requirements-completed: [DATA-03]

duration: 90min
completed: 2026-06-21
---

# Phase 1 Plan 06: Frontend + Docker Summary

**Single-jar packaging via frontend-maven-plugin, Vite React skeleton with Vitest/Playwright scaffold, and GraalVM JDK 21 multi-stage Dockerfile.**

## Accomplishments
- `mock-board-ui/`: Vite 8 + React 19 + TS 6; `vite build` outDir → `../src/main/resources/static`.
- `frontend-maven-plugin` 2.0.1 bound to `prepare-package` only (Node 22.12 + `npm ci` + build).
- `mvn package` produces jar with `static/index.html` embedded.
- Vitest smoke (`App.smoke.test.tsx`) green; Playwright config scaffolded.
- Dockerfile: multi-stage GraalVM community JDK 21; EXPOSE 8080/8081; VOLUME /data.

## Task Commits
- `feat(deploy): Vite React skeleton + frontend-maven-plugin + Dockerfile (01-06)`

## Deviations
- **Podman local build**: `podman build` failed pulling `ghcr.io/graalvm/jdk-community:21` (network EOF during blob copy). `mvn package` and `mvn verify` succeed locally; container image build is manual-retry when network stable.
- **Dockerfile image**: switched from Oracle `container-registry.oracle.com/graalvm/jdk:21` (stuck pull) to `ghcr.io/graalvm/jdk-community:21` per RESEARCH A2 fallback.

## npm Gate
- User approved 8 official packages (checkpoint Task 1).

## Self-Check: PASSED (package + vitest); Podman build deferred (network)
