plugins {
    id("java-library")
    id("com.gradleup.shadow") version "9.3.1"
    id("hytale-dev")
}

group = findProperty("pluginGroup") as String? ?: "com.example"
version = findProperty("pluginVersion") as String? ?: "1.0.0"
description = findProperty("pluginDescription") as String? ?: "A Hytale plugin"

repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    // Hytale Server API (decompiled from server JAR)
    compileOnly(files("libs/hytale-server.jar"))
    
    // Common dependencies (will be bundled in JAR)
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("org.jetbrains:annotations:24.1.0")
    
    // Test dependencies
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// Configure Hytale development environment
hytaleDev {
    // Patchline: "release" or "beta"
    patchline = "release"
    
    // Server memory allocation
    memory = "4G"
    
    // Server port (UDP)
    serverPort = 5520
    
    // Enable for plugin development (disables crash reporting)
    disableSentry = true
    
    // Accept early/experimental plugin APIs
    acceptEarlyPlugins = true
}

tasks {
    compileJava {
        options.encoding = Charsets.UTF_8.name()
        options.release = 21
    }
    
    processResources {
        filteringCharset = Charsets.UTF_8.name()
        
        val props = mapOf(
            "group" to project.group,
            "version" to project.version,
            "description" to project.description
        )
        inputs.properties(props)
        
        filesMatching("manifest.json") {
            expand(props)
        }
    }
    
    shadowJar {
        archiveBaseName.set(rootProject.name)
        archiveClassifier.set("")
        
        // Relocate dependencies to avoid conflicts with server
        relocate("com.google.gson", "${project.group}.libs.gson")
        
        minimize()
    }
    
    test {
        useJUnitPlatform()
    }
    
    build {
        dependsOn(shadowJar)
    }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}
