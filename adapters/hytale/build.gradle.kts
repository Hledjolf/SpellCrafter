// The Hytale plugin. The server jar is the API: compile-only, never bundled. The game-agnostic core is merged into
// the plugin jar, so server owners install a single file.
val hytaleServerJar = (findProperty("hytaleServerJar") as String?)
    ?: "${System.getenv("APPDATA")}/Hytale/install/release/package/game/latest/Server/HytaleServer.jar"
val mods = "${System.getenv("APPDATA")}/Hytale/UserData/Mods"

// CommandDeck's condition library and BuffEffects' API: compile-only. At run time they come from those mods' jars.
val commandDeckJar = (findProperty("commandDeckJar") as String?) ?: "$mods/CommandDeck-1.4.6.jar"
val buffEffectsJar = (findProperty("buffEffectsJar") as String?) ?: "$mods/BuffEffects-1.1.1.jar"

dependencies {
    "implementation"(project(":core"))
    "compileOnly"(files(commandDeckJar))
    "compileOnly"(files(buffEffectsJar))
    "compileOnly"(files(hytaleServerJar))
}

tasks.named<ProcessResources>("processResources") {
    inputs.property("version", rootProject.version.toString())
    filesMatching("manifest.json") { expand("version" to rootProject.version.toString()) }
    exclude("**/WITHHELD.md")
}

// The vessels' textures and icons are recoloured from Hytale's own art, so they aren't in this repository (each art
// folder's WITHHELD.md says what they are). Without them the jar would have items with no textures: the build stops
// and says so. The complete mod is on CurseForge. To build one anyway, pass -PwithoutArt.
val withoutArt = hasProperty("withoutArt")
val checkArt = tasks.register("checkArt") {
    val items = file("src/main/resources/Server/Item/Items/SpellCrafter")
    val common = file("src/main/resources/Common")
    doLast {
        val wanted = sortedSetOf<String>()
        items.listFiles { f -> f.name.endsWith(".json") }?.forEach { f ->
            Regex("\"(Icon|Texture)\"\\s*:\\s*\"((Icons/ItemsGenerated/SpellCrafter_|Items/SpellCrafter/)[^\"]+)\"")
                .findAll(f.readText()).forEach { wanted.add(it.groupValues[2]) }
        }
        val missing = wanted.filter { !File(common, it).isFile }
        if (missing.isEmpty()) return@doLast
        val note = "${missing.size} of ${wanted.size} textures and icons are withheld (see " +
            "src/main/resources/Common/Items/SpellCrafter/WITHHELD.md and Common/Icons/ItemsGenerated/WITHHELD.md): " +
            "they're made from Hytale's own art. The complete mod is on CurseForge."
        if (withoutArt) logger.warn("checkArt: $note Building without them (-PwithoutArt): the vessels will have no textures.")
        else throw GradleException("$note To build a jar without them anyway, pass -PwithoutArt.")
    }
}

tasks.named<Jar>("jar") {
    dependsOn(checkArt)
    archiveBaseName.set("SpellCrafter")
    destinationDirectory.set(rootProject.layout.buildDirectory.dir("mods"))
    from(project(":core").extensions.getByType<SourceSetContainer>()["main"].output)
    if (rootProject.extra["isReleaseBuild"] != true) from(rootProject.tasks.named("buildRecord"))
    if (rootProject.file("LICENSE").exists()) from(rootProject.file("LICENSE"))
}
