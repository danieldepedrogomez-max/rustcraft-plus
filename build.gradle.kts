plugins {
    java
    id("com.gradleup.shadow") version "8.3.6"
}

group = "com.rustcraft"
version = "1.0.0"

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

val jdk24Home = file("C:/Program Files/Java/jdk-24")

tasks.withType<JavaCompile>().configureEach {
    options.isFork = true
    options.forkOptions.javaHome = jdk24Home
    options.encoding = "UTF-8"
    options.release.set(21)
}

tasks.test {
    executable = file("C:/Program Files/Java/jdk-24/bin/java.exe").absolutePath
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
    }
}

tasks.shadowJar {
    archiveClassifier.set("")
    relocate("com.zaxxer.hikari", "com.rustcraft.libs.hikari")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

tasks.processResources {
    filteringCharset = "UTF-8"
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("plugin.yml") {
        expand(props)
    }
}
