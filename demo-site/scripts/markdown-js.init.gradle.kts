// The legacy KuiklyMarkdown KLIB embeds the parser; keep one copy in the mixed host's JS link.
gradle.projectsEvaluated {
    rootProject.findProject(":shared")?.configurations?.named("jsRuntimeClasspath") {
        exclude(mapOf("group" to "org.jetbrains", "module" to "markdown"))
        exclude(mapOf("group" to "org.jetbrains", "module" to "markdown-js"))
    }
}
