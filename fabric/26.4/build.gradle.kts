plugins {
    id("net.fabricmc.fabric-loom") version "1.19.+"
    id("java")
}

val modId = "useful_ores"
val modVersion = project.findProperty("mod_version") as String? ?: "2.2.2-26.4"
val minecraftVersion = project.findProperty("minecraft_version") as String? ?: "26.4"
val fabricLoaderVersion = project.findProperty("fabric_loader_version") as String? ?: "0.20.1"
val fabricApiVersion = project.findProperty("fabric_api_version") as String? ?: "0.169.2+26.4"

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

val vanillaMode = (project.findProperty("vanilla") as String?)?.toBoolean() == true ||
    (project.findProperty("vanillaMode") as String?)?.toBoolean() == true

loom {
    runs {
        configureEach {
            vmArgs("-XX:+UseZGC", "-Xms2G", "-Xmx4G")
            if (vanillaMode) {
                vmArgs("-Duseful_ores.vanilla_mode=true")
            }
        }
    }
}

repositories {
    mavenCentral()
    maven {
        name = "CurseMaven"
        url = uri("https://www.cursemaven.com")
    }
}

                                                                                    
                                                                                     
                                          
                                                                                      
                                                                                        
                                                                                        
                                                                                                    
                                                                                         
                                                                                        
                                  
dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:$fabricLoaderVersion")
    implementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

                                                                                                          
    // GeckoLib removed in 26.4-test (replaced by native BedrockGeoModel renderer)
                                                                                                                           
    compileOnly("curse.maven:jei-238222:9068072")

                                                                                     
                                                                                      
                                                                             
                                                                                    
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
