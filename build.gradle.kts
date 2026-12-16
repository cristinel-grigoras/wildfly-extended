import java.io.File

plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.1.20"
    id("org.jetbrains.intellij.platform") version "2.10.2"
}

group = "ro.gs1.idea"
version = "2.0.1"

repositories {
    mavenCentral()
    maven("https://packages.jetbrains.team/maven/p/ij/intellij-dependencies")
    intellijPlatform {
        defaultRepositories()
    }
}

// Read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html
dependencies {
    intellijPlatform {
        // Build against the lowest supported IDE (sinceBuild 252); no Ultimate-only plugins are needed anymore
        intellijIdeaUltimate("2025.2.1")
        testFramework(org.jetbrains.intellij.platform.gradle.TestFrameworkType.Platform)
        bundledPlugin("com.intellij.java")
    }
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.intellij.remoterobot:remote-robot:0.11.23")
    testImplementation("com.intellij.remoterobot:remote-fixtures:0.11.23")
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "252.25557"
        }

        changeNotes = """
            <h3>2.0.1</h3>
            <ul>
                <li>Compatibility with IntelliJ IDEA 2026.3: replaced an API scheduled for removal
                    (WildFly home folder chooser)</li>
            </ul>
            <h3>2.0.0</h3>
            <ul>
                <li><b>No JBoss plugin dependency</b> — the retired bundled JBoss/WildFly plugin is replaced by
                    a standalone <i>WildFly Extended</i> run configuration (works without Java EE plugins)</li>
                <li><b>Direct Java launch</b> — WildFly via <code>jboss-modules.jar</code>, legacy JBoss AS via
                    <code>bin/run.jar</code> (<code>org.jboss.Main</code>)</li>
                <li><b>Deployment and Logs tabs</b> — deploy artifacts/external files before start, tail
                    <code>server.log</code></li>
            </ul>
            <h3>1.1.0</h3>
            <ul>
                <li><b>Server type detection</b> — automatically detects WildFly vs legacy JBoss AS
                    by checking for <code>bin/standalone.sh</code> or <code>bin/run.sh</code></li>
                <li><b>Server type label</b> — shows "Server: WildFly", "Server: JBoss AS", or
                    "Server: Unknown" at the top of the settings tab</li>
                <li><b>Adaptive UI</b> — hides the profile selector for legacy JBoss AS servers
                    (which don't have <code>standalone/configuration/</code> profiles)</li>
                <li><b>Command preview</b> — shows <code>run.sh</code> for legacy JBoss,
                    <code>standalone.sh</code> for WildFly; omits profile <code>-D</code> param
                    for legacy servers</li>
                <li><b>Publishing support</b> — added JetBrains Marketplace publishing configuration</li>
            </ul>
            <h3>1.0.0</h3>
            <ul>
                <li>Initial release: profile selector, memory settings, system properties table,
                    live command preview</li>
            </ul>
        """.trimIndent()
    }

    publishing {
        token = providers.gradleProperty("intellijPublishToken")
    }
}

tasks {
    // Set the JVM compatibility versions
    withType<JavaCompile> {
        sourceCompatibility = "21"
        targetCompatibility = "21"
    }

    // Copy the IDE license into the sandbox so com.intellij.modules.ultimate is not disabled
    runIde {
        // Capture only CC-serializable values (no script references) for the action below
        val sandboxConfigDir = sandboxConfigDirectory
        val licenseSource = File(System.getProperty("user.home"), ".config/JetBrains/IntelliJIdea2025.3/idea.key")
        doFirst {
            if (licenseSource.exists()) {
                licenseSource.copyTo(sandboxConfigDir.get().asFile.resolve("idea.key"), overwrite = true)
            }
        }
    }
}

// Separate source set for UI tests (run against external IDE with Robot Server)
sourceSets {
    create("uiTest") {
        kotlin.srcDir("src/uiTest/kotlin")
        resources.srcDir("src/uiTest/resources")
    }
}

val uiTestImplementation by configurations.getting
val uiTestRuntimeOnly by configurations.getting

dependencies {
    uiTestImplementation("com.intellij.remoterobot:remote-robot:0.11.23")
    uiTestImplementation("com.intellij.remoterobot:remote-fixtures:0.11.23")
    uiTestImplementation("com.squareup.okhttp3:okhttp:3.14.9")
    uiTestImplementation("junit:junit:4.13.2")
}

tasks.register<Test>("uiTest") {
    description = "Run UI tests against a running IDE with Robot Server"
    group = "verification"
    testClassesDirs = sourceSets["uiTest"].output.classesDirs
    classpath = sourceSets["uiTest"].runtimeClasspath
    // Gson needs reflective access to java.lang on JDK 21+
    jvmArgs(
        "--add-opens", "java.base/java.lang=ALL-UNNAMED",
        "--add-opens", "java.base/java.io=ALL-UNNAMED",
        "--add-opens", "java.base/java.util=ALL-UNNAMED",
    )
}

intellijPlatformTesting {
    runIde {
        register("runIdeForUiTests") {
            task {
                jvmArgumentProviders += CommandLineArgumentProvider {
                    listOf(
                        "-Drobot-server.port=8082",
                        "-Djb.privacy.policy.text=<!--999.999-->",
                        "-Djb.consents.confirmation.enabled=false",
                    )
                }
                // Copy the IDE license into the sandbox
                // Capture only CC-serializable values (no script references) for the action below
                val sandboxConfigDir = sandboxConfigDirectory
                val licenseSource = File(System.getProperty("user.home"), ".config/JetBrains/IntelliJIdea2025.3/idea.key")
                doFirst {
                    if (licenseSource.exists()) {
                        licenseSource.copyTo(sandboxConfigDir.get().asFile.resolve("idea.key"), overwrite = true)
                    }
                }
            }
            plugins {
                robotServerPlugin()
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

