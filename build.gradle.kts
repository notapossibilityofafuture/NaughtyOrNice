plugins {
    kotlin("jvm") version "2.0.21"
    id("com.gradleup.shadow") version "9.6.1"
}

group = "com.napoaf"
version = "0.7.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Provided by the server at runtime (includes Adventure and the SQLite JDBC driver).
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")

    // Shaded and relocated into the final jar.
    implementation(kotlin("stdlib"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")

    // Unit tests for the pure rule logic (no server needed).
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(21)
}

tasks {
    test {
        useJUnitPlatform()
    }

    processResources {
        filesMatching("plugin.yml") {
            expand("version" to project.version)
        }
    }

    shadowJar {
        archiveClassifier.set("")
        relocate("kotlin", "com.napoaf.naughtyornice.libs.kotlin")
        relocate("kotlinx", "com.napoaf.naughtyornice.libs.kotlinx")
        relocate("org.jetbrains", "com.napoaf.naughtyornice.libs.jetbrains")
        relocate("org.intellij", "com.napoaf.naughtyornice.libs.intellij")
    }

    build {
        dependsOn(shadowJar)
    }
}
