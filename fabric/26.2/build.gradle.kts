plugins {
    id("net.fabricmc.fabric-loom") version "1.17.+"
    id("java")
}

val modId = "useful_ores"
val modVersion = project.findProperty("mod_version") as String? ?: "2.2.1-26.2"
val minecraftVersion = project.findProperty("minecraft_version") as String? ?: "26.2"
val fabricLoaderVersion = project.findProperty("fabric_loader_version") as String? ?: "0.18.6"
val fabricApiVersion = project.findProperty("fabric_api_version") as String? ?: "0.152.2+26.2"

group = "com.neutrinodust"
version = modVersion

base {
    archivesName.set("useful-ores-fabric")
}

// Release JAR: useful-ores-fabric-<version>-<minecraft-version>.jar
// Loom may register remapJar after this script's initial configuration phase.
// configureEach defers configuration until the task is registered.
tasks.configureEach {
    if (name == "remapJar") {
        (this as org.gradle.api.tasks.bundling.AbstractArchiveTask).archiveClassifier.set(minecraftVersion)
    }
}

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

repositories {
    mavenCentral()
    maven {
        name = "Modrinth"
        url = uri("https://api.modrinth.com/maven")
    }
}

                                                                                    
                                                                                         
                                                                                      
                                                                                        
                                                                                        
                                                                                                    
                                                                                         
                                                                                        
                                  
dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:$fabricLoaderVersion")
    implementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

                                                                                                          
    implementation(files("libs/geckolib-fabric-26.2-5.5.5.jar"))

                                                                                     
                                                                                      
                                                                             
                                                                                    
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("fabric.mod.json") {
        expand(mutableMapOf("version" to project.version))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}
