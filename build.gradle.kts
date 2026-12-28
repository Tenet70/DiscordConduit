plugins {
    java
    id("com.gradleup.shadow") version "8.3.5"
}

group = "com.discordconduit"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
    compileOnly("org.apache.logging.log4j:log4j-core:2.24.1")

    implementation("net.dv8tion:JDA:5.3.0") {
        exclude(module = "opus-java")
        exclude(module = "tink")
    }
    implementation("org.bstats:bstats-bukkit:3.1.0")
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks {
    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(21)
        val javacHome = providers.gradleProperty("javacHome").orNull
        if (javacHome != null) {
            options.isFork = true
            options.forkOptions.javaHome = file(javacHome)
        }
    }

    processResources {
        val props = mapOf("version" to project.version)
        inputs.properties(props)
        filteringCharset = "UTF-8"
        filesMatching("plugin.yml") {
            expand(props)
        }
    }

    shadowJar {
        archiveBaseName.set("DiscordConduit")
        archiveVersion.set(project.version.toString())
        archiveClassifier.set("")

        relocate("net.dv8tion.jda", "com.discordconduit.libs.jda")
        relocate("org.bstats", "com.discordconduit.libs.bstats")
        relocate("okhttp3", "com.discordconduit.libs.okhttp3")
        relocate("okio", "com.discordconduit.libs.okio")
        relocate("com.neovisionaries.ws", "com.discordconduit.libs.ws")
        relocate("com.fasterxml.jackson", "com.discordconduit.libs.jackson")
        relocate("gnu.trove", "com.discordconduit.libs.trove")
        relocate("org.apache.commons.collections4", "com.discordconduit.libs.collections4")
        relocate("kotlin", "com.discordconduit.libs.kotlin")
    }

    build {
        dependsOn(shadowJar)
    }
}
