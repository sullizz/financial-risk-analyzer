plugins {
    id("org.jetbrains.intellij.platform") version "2.3.0"
    id("org.jetbrains.kotlin.jvm") version "2.0.21"
}

group = "com.risk.analyzer"
version = "1.0.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

intellijPlatform {
    buildSearchableOptions = false
    instrumentCode = false
}

dependencies {
    intellijPlatform {
        create("IC", "2024.2")
        bundledPlugin("com.intellij.java")
        bundledPlugin("Git4Idea")
    }

    implementation(project(":plugin-core"))
    implementation(project(":plugin-analysis"))
    implementation(project(":plugin-llm"))
    implementation(project(":plugin-rules"))
    implementation(project(":plugin-ui"))
}

kotlin {
    jvmToolchain(21)
}

tasks {
    patchPluginXml {
        sinceBuild.set("242")
        untilBuild.set("243.*")
    }
}
