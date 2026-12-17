plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    id("com.google.devtools.ksp")
}

// Keep the Compose parser isolated from the legacy DSL KLIB in :shared.
kotlin {
    js(IR) {
        browser {
            webpackTask { outputFileName = "agent-markdown.js" }
            commonWebpackConfig {
                output?.library = null
                devtool = "source-map"
            }
        }
        binaries.executable()
    }

    sourceSets.jsMain.dependencies {
        implementation(project(":kuiklychat-compose"))
        implementation("com.tencent.kuikly-open:core:${Version.getKuiklyVersion()}")
        implementation("com.tencent.kuikly-open:core-annotations:${Version.getKuiklyVersion()}")
    }
}

dependencies {
    add("kspJs", "com.tencent.kuikly-open:core-ksp:${Version.getKuiklyVersion()}")
}
