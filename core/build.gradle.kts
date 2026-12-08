import net.labymod.labygradle.common.extension.LabyModAnnotationProcessorExtension.ReferenceType

dependencies {
    labyProcessor()
    api(project(":api"))

    // An example of how to add an external dependency that is used by the addon.
    // addonMavenDependency("org.jeasy:easy-random:5.0.0")
}

labyModAnnotationProcessor {
    referenceType = ReferenceType.DEFAULT
}
// Checks the tab filters against sample chat lines. Lives in the test sources, so it is not part
// of the addon jar: gradlew :core:checkFilters
tasks.register<JavaExec>("checkFilters") {
    group = "verification"
    description = "Checks every sample chat line against every tab template."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("de.amando.opsuchtchat.core.FilterCheck")
}

// The LabyMod annotation processor is only meant for the addon sources.
tasks.named<JavaCompile>("compileTestJava") {
    options.annotationProcessorPath = files()
    options.compilerArgs.add("-proc:none")
}

// There are no JUnit tests; "gradlew build" runs the filter check instead.
tasks.named<Test>("test") {
    failOnNoDiscoveredTests = false
    dependsOn("checkFilters")
}

// The LabyMod launcher shows an addon's icon from the "icon" field of addon.json (store addons get
// theirs from the store). LabyGradle has no property for it, so it is added after the annotation
// processor has written addon.json. In game the icon is read from assets/opsuchtchat/textures/icon.png.
tasks.named<JavaCompile>("compileJava") {
    doLast {
        val addonJson = destinationDirectory.get().file("addon.json").asFile
        if (addonJson.exists()) {
            val text = addonJson.readText().trimEnd()
            if (!text.contains("\"icon\"") && text.endsWith("}")) {
                addonJson.writeText(
                    text.dropLast(1) + ",\"icon\":\"assets/opsuchtchat/textures/icon.png\"}"
                )
            }
        }
    }
}
