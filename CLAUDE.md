# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is a **WildFly Extended** IntelliJ Platform plugin (`ro.gs1.idea.wildfly-extended`), written in Kotlin and built with Gradle. It extends the bundled WildFly application server support in IntelliJ IDEA Ultimate by providing a custom run configuration that launches WildFly directly via `java` + `jboss-modules.jar` (bypassing `standalone.sh`), with UI for memory settings, profile selection, and custom `-D` system properties.

Targets IntelliJ IDEA 2025.2+ (sinceBuild `252.25557`) and requires JVM 21.

## Build Commands

- **Build:** `./gradlew build`
- **Run plugin in sandbox IDE:** `./gradlew runIde`
- **Run tests:** `./gradlew test`
- **Run a single test:** `./gradlew test --tests "fully.qualified.TestClassName.testMethod"`
- **Verify plugin compatibility:** `./gradlew verifyPlugin`
- **Publish plugin:** `./gradlew publishPlugin`

## Architecture

- **Build system:** Gradle with `org.jetbrains.intellij.platform` plugin (v2.10.2) and Kotlin JVM (v2.1.20). Uses a local IntelliJ installation as the platform dependency (path in `build.gradle.kts`).
- **Plugin manifest:** `src/main/resources/META-INF/plugin.xml` — declares extensions, dependencies, and the resource bundle
- **Source package:** `ro.gs1.idea.wildflyextended` under `src/main/kotlin/`
- **Plugin dependencies:** Depends on bundled plugins `com.intellij.javaee`, `com.intellij.javaee.app.servers.integration`, and `JBoss` (WildFly) — requires IntelliJ IDEA Ultimate
- **Gradle config cache and build cache** are enabled in `gradle.properties`

### Run Configuration Components

The plugin registers a single `configurationType` extension with four interconnected classes:

- **`WildFlyExtRunConfigurationType`** — Registers the run config type and its `ConfigurationFactory` with IntelliJ
- **`WildFlyExtRunConfiguration`** — Stores all config state (WildFly home, profile, memory, `-D` params). Persists via XML (`readExternal`/`writeExternal`)
- **`WildFlyExtSettingsEditor`** — Swing UI for the run configuration dialog. Discovers WildFly servers from `ApplicationServersManager` and `WILDFLY_HOME`/`JBOSS_HOME` env vars. Auto-detects XML profiles from `standalone/configuration/`
- **`WildFlyExtRunState`** — Builds the `java` command line with JVM args, WildFly directory system properties, user `-D` params, and launches `org.jboss.modules.Main` as the entry point

### Localization

`DynamicBundle`-based `MyMessageBundle` with properties in `src/main/resources/messages/MyMessageBundle.properties`.

### Instructions
- Create a temp folder in current project, for temporary files. Exclude from git.
- Create a plan folder where to persist plans
- Output command in temporary files and read from file. Use unique sortable names from temp files.