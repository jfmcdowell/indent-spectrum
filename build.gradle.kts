import org.jetbrains.intellij.platform.gradle.tasks.aware.SplitModeAware
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    kotlin("jvm") version "2.5.0"
    id("org.jlleitschuh.gradle.ktlint") version "15.0.1"
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "dev.indentspectrum"
version = "0.3.2"

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

val platformVersion = providers.gradleProperty("platformVersion").get()
val localIde = providers.gradleProperty("webstormPath").orNull
    ?: file("/Applications/WebStorm.app").takeIf { it.isDirectory }?.absolutePath

dependencies {
    intellijPlatform {
        if (localIde != null) local(localIde) else webstorm(platformVersion)
    }
    // Starter can bring in the Vintage engine alongside Jupiter.
    testUiRuntimeOnly("junit:junit:4.13.2")
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    jvmToolchain(25)
    // WebStorm 263 supplies Kotlin 2.4 at runtime.
    compilerOptions {
        apiVersion.set(KotlinVersion.KOTLIN_2_4)
        // Inherit IDE listener defaults without generating bridges to deprecated and experimental methods.
        jvmDefault.set(JvmDefaultMode.NO_COMPATIBILITY)
    }
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion { sinceBuild = providers.gradleProperty("pluginSinceBuild") }
    }
    pluginVerification {
        ides {
            val targets = providers.gradleProperty("verificationTargets").orNull
            if (targets == null) {
                current()
            } else {
                targets.split(",").forEach { target ->
                    if (target == platformVersion && localIde == null) current() else create("WS", target)
                }
            }
        }
    }
}

ktlint { version.set("2.0.0") }

tasks.test { useJUnitPlatform() }

// Install the probe alongside the unmodified distribution, only in Starter's temporary IDE.
val visualProbeJar = tasks.register<Jar>("visualProbeJar") {
    archiveFileName.set("visual-probe.jar")
    destinationDirectory.set(layout.buildDirectory.dir("test-probe"))
    from(sourceSets.test.get().output) { include("dev/indentspectrum/visual/**") }
    from("src/testUi/fixture")
}

val visualProbe = tasks.register<Zip>("visualProbe") {
    archiveFileName.set("visual-probe.zip")
    destinationDirectory.set(layout.buildDirectory.dir("test-probe"))
    into("visual-probe/lib") { from(visualProbeJar) }
}

// JetBrains Starter uses MultiRoutingFsPath when unpacking the Linux IDE archive.
tasks.withType<Test>().configureEach {
    if (name == "testUi") {
        jvmArgs("--add-exports=java.base/sun.nio.fs=ALL-UNNAMED")
        inputs.property("screenshots", providers.environmentVariable("SPECTRUM_VISUAL_TEST").orElse("false"))
        inputs.file(visualProbe.flatMap { it.archiveFile })
        systemProperty("visual.probe", visualProbe.get().archiveFile.get().asFile.absolutePath)
    }
}

intellijPlatformTesting.runIde.register("runIdeRemote") {
    splitMode = true
    pluginInstallationTarget = SplitModeAware.PluginInstallationTarget.FRONTEND
}

tasks.processResources { from(listOf("LICENSE", "NOTICE")) { into("META-INF") } }
