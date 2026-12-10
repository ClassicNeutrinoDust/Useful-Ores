plugins {
    java
    id("net.neoforged.moddev") version "2.0.+"
}

val modId = "useful_ores"
val modVersion = project.findProperty("mod_version") as String? ?: "2.2.2-26.2"
val neoForgeVersion = project.findProperty("neoforge_version") as String? ?: "26.2.0.88"
val minecraftVersion = project.findProperty("minecraft_version") as String? ?: "26.2"

group = "com.neutrinodust"
version = modVersion

base {
    archivesName.set("useful-ores-neoforge")
}

// Release JAR: useful-ores-neoforge-<version>-<minecraft-version>.jar
tasks.named("jar") {
    (this as org.gradle.api.tasks.bundling.AbstractArchiveTask).archiveClassifier.set(minecraftVersion)
}

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

neoForge {
    version = neoForgeVersion

    parchment {
                                                                                      
                                                                   
                                    
                                                           
    }

    runs {
        create("client") {
            client()
        }
        create("server") {
            server()
        }
        create("data") {
            data()
        }
        configureEach {
            systemProperty("neoforge.enabledGameTestNamespaces", modId)
        }
    }

    mods {
        create(modId) {
            sourceSet(sourceSets.main.get())
        }
    }
}

sourceSets.main {
    resources.srcDir("src/generated/resources")
}

repositories {
    mavenCentral()
    maven {
        name = "Modrinth"
        url = uri("https://api.modrinth.com/maven")
    }
    maven {
        name = "NeoForged"
        url = uri("https://maven.neoforged.net/releases")
    }
}

dependencies {
                                                           
    implementation(files("libs/geckolib-neoforge-26.2-5.5.6.jar"))

}


// Compile localized Java source with UTF-8 on every operating system.
tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}
