plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
    `java-library`
}

buildscript {
    repositories { mavenCentral() }
    dependencies { classpath("org.yaml:snakeyaml:2.5") }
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

// ---------------------------------------------------------------------------
// Generates vanilla shaped recipes from recipes.yml so the effects show up in
// the vanilla recipe book and in recipe viewers such as JEI/REI.
// ---------------------------------------------------------------------------
val generatedRecipes = layout.buildDirectory.dir("generated/recipes")

val generateRecipes = tasks.register("generateRecipes") {
    description = "Turns recipes.yml into datapack recipe JSON files"
    group = "build"

    val source = file("src/main/resources/recipes.yml")
    inputs.file(source)
    outputs.dir(generatedRecipes)

    doLast {
        @Suppress("UNCHECKED_CAST")
        val yaml = org.yaml.snakeyaml.Yaml()
        val root: Map<String, Any?> = source.inputStream().use { input ->
            yaml.load(input) as Map<String, Any?>
        }

        // Display names so recipe viewers such as JEI show the real effect name
        val langFile = file("src/main/resources/lang/base/en_US.yml")
        val names: Map<String, String> = if (langFile.exists()) {
            @Suppress("UNCHECKED_CAST")
            val lang: Map<String, Any?> = langFile.inputStream().use { input ->
                yaml.load(input) as Map<String, Any?>
            }

            lang.mapNotNull { (key, value) ->
                if (!key.endsWith("_name") || value == null) return@mapNotNull null
                val plain = value.toString().replace(Regex("<[^>]*>"), "").trim()
                key.removeSuffix("_name") to plain
            }.toMap()
        } else {
            emptyMap()
        }

        val outputDir = generatedRecipes.get().dir("data/infuse/recipe").asFile
        outputDir.deleteRecursively()
        outputDir.mkdirs()

        var written = 0

        root.forEach { (key, rawEntry) ->
            if (key.startsWith("aug_")) return@forEach
            if (rawEntry !is Map<*, *>) return@forEach

            val shape = (rawEntry["shape"] as? List<*>)?.map { it.toString() } ?: return@forEach
            val ingredients = rawEntry["ingredients"] as? Map<*, *> ?: return@forEach

            if (shape.size != 3 || shape.any { it.length != 3 }) {
                logger.warn("Skipping recipe '$key': shape must be 3x3")
                return@forEach
            }

            val keyEntries = ingredients.entries.joinToString(",\n    ") { (label, item) ->
                val id = item.toString().lowercase().let {
                    if (it.contains(":")) it else "minecraft:$it"
                }
                "\"${label.toString().take(1)}\": \"$id\""
            }

            val pattern = shape.joinToString(",\n    ") { "\"$it\"" }
            val displayName = names[key] ?: "Infuse Effect"

            val json = """
            {
              "type": "minecraft:crafting_shaped",
              "group": "infuse_effects",
              "key": {
                $keyEntries
              },
              "pattern": [
                $pattern
              ],
              "result": {
                "id": "minecraft:potion",
                "count": 1,
                "components": {
                  "minecraft:custom_name": {"text": "$displayName"},
                  "minecraft:custom_data": {
                    "infuse_effect": "infuse:$key"
                  }
                }
              }
            }
            """.trimIndent()

            File(outputDir, "$key.json").writeText(json, Charsets.UTF_8)
            written++
        }

        logger.lifecycle("Generated $written Infuse recipe files")
    }
}

sourceSets.main {
    resources.srcDir(generateRecipes)
}
