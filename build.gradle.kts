import java.security.MessageDigest

plugins {
    java
    id("com.gradleup.shadow") version "8.3.6"
}

group = "com.rustcraft"
version = "0.9.0-SNAPSHOT"

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
}

configurations.compileClasspath {
    attributes {
        attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 25)
    }
}
configurations.testCompileClasspath {
    attributes {
        attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 25)
    }
}
configurations.testRuntimeClasspath {
    attributes {
        attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 25)
    }
}

dependencies {
    // Paper API 26.2 (build 134-stable, latest stable for MC 26.2)
    compileOnly("io.papermc.paper:paper-api:26.2.build.134-stable")

    // Vault API (Soft-dependency)
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1")

    // PlaceholderAPI (Soft-dependency via JitPack)
    compileOnly("com.github.placeholderapi:placeholderapi:2.11.6")

    // HikariCP shaded for lightweight async SQLite connection pooling
    implementation("com.zaxxer:HikariCP:6.2.1")

    // SQLite JDBC driver for offline/embedded testing
    testImplementation("org.xerial:sqlite-jdbc:3.49.1.0")

    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.27.3")
    testImplementation("org.mockito:mockito-core:5.14.2")
    testImplementation("org.mockito:mockito-junit-jupiter:5.14.2")
}

val localJdk24 = file("C:/Program Files/Java/jdk-24")

tasks.withType<JavaCompile>().configureEach {
    if (localJdk24.isDirectory) {
        options.isFork = true
        options.forkOptions.javaHome = localJdk24
    }
    options.encoding = "UTF-8"
    options.release.set(21)
}

tasks.test {
    if (localJdk24.isDirectory) {
        executable = file("C:/Program Files/Java/jdk-24/bin/java.exe").absolutePath
    }
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
    }
}

tasks.shadowJar {
    archiveClassifier.set("")
    relocate("com.zaxxer.hikari", "com.rustcraft.libs.hikari")
}

val packageResourcePack by tasks.registering(Zip::class) {
    group = "distribution"
    description = "Packages resourcepack/ into a deterministic Minecraft ZIP and writes its SHA-1 checksum."
    from(layout.projectDirectory.dir("resourcepack"))
    archiveFileName.set("rustcraft-plus-rp-${project.version}.zip")
    destinationDirectory.set(layout.buildDirectory.dir("libs"))
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true

    doLast {
        val zipFile = archiveFile.get().asFile
        val digest = MessageDigest.getInstance("SHA-1")
        zipFile.inputStream().use { input ->
            val buf = ByteArray(8192)
            var read = input.read(buf)
            while (read != -1) {
                digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        val sha1Hex = digest.digest().joinToString("") { "%02x".format(it) }
        val sha1File = File(zipFile.parentFile, "rustcraft-plus-rp-${project.version}.sha1")
        sha1File.writeText(sha1Hex + "\n", Charsets.UTF_8)
        logger.lifecycle("Packaged Resource Pack: ${zipFile.name} (${zipFile.length()} bytes) | SHA-1: $sha1Hex")
    }
}

tasks.build {
    dependsOn(tasks.shadowJar, packageResourcePack)
}

tasks.processResources {
    filteringCharset = "UTF-8"
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("plugin.yml") {
        expand(props)
    }
}
