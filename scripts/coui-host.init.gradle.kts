// Compile the pinned source against the host's Skia/Compose ABI without changing the submodule.
gradle.settingsEvaluated {
    if (rootProject.name == "compose-coui-ui") {
        val catalog = settingsDir.resolve("../../gradle/libs.versions.toml").readText()
        val compose = Regex("(?m)^cmp = \"([^\"]+)\"").find(catalog)!!.groupValues[1]
        dependencyResolutionManagement.versionCatalogs.maybeCreate("libs")
            .version("jetbrains-compose-multiplatform", compose)
    }
}
