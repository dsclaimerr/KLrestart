plugins {
    java
}

group = "ru.kotland"
description = "Lightweight scheduled auto-restart plugin for Paper/Purpur 1.21.11"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.helpch.at/releases/")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

val paperApiVersion: String = project.property("paperApiVersion") as String
val papiVersion: String = project.property("papiVersion") as String

dependencies {
    // compileOnly only: nothing ends up in the jar; every dependency ships with the Paper/Purpur runtime.
    compileOnly("io.papermc.paper:paper-api:$paperApiVersion")
    compileOnly("me.clip:placeholderapi:$papiVersion")

    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("io.papermc.paper:paper-api:$paperApiVersion")
    testImplementation("org.mockito:mockito-core:5.12.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.12.0")
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v1.21:4.116.3")
}

tasks.named<ProcessResources>("processResources") {
    // Version from gradle.properties is substituted into plugin.yml.
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
    inputs.property("version", project.version)
}

tasks.named<Test>("test") {
    useJUnitPlatform()
}

tasks.named<Jar>("jar") {
    archiveBaseName = "KLrestart"
}
