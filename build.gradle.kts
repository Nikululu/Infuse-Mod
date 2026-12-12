plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
    `java-library`
}

val modGroup: String = project.property("group") as String
val modVersion: String = project.property("version") as String
val minecraftVersion: String = project.property("minecraft_version") as String
val loaderVersion: String = project.property("loader_version") as String
val fabricApiVersion: String = project.property("fabric_api_version") as String
val javaVersion: Int = (project.property("java_version") as String).toInt()

group = modGroup
version = modVersion

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:$loaderVersion")
    implementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

    // Optional at runtime: shipped via jar-in-jar of LuckPerms. Only referenced when present.
    compileOnly("me.lucko:fabric-permissions-api:0.7.2")

    // YAML parsing for the config/recipes/lang files
    implementation("org.yaml:snakeyaml:2.5")
    include("org.yaml:snakeyaml:2.5")
}

java {
    toolchain { languageVersion = JavaLanguageVersion.of(javaVersion) }
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = javaVersion
}

tasks.processResources {
    val props = mapOf(
        "version" to modVersion,
        "minecraft_version" to minecraftVersion,
        "loader_version" to loaderVersion,
    )
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("fabric.mod.json") { expand(props) }
}
