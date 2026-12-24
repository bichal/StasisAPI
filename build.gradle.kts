import net.bichal.gradle.BichalModExtension
import net.bichal.gradle.gameRuns

// Shared build logic: bichal-build-logic's bichal.neoforge-mod (dependencies,
// resources, legal files, natives, buildAndCollect). Only what is specific to
// Stasis belongs here.
plugins {
    id("bichal.neoforge-mod")
    `maven-publish`
    idea
}

val modProps = extensions.getByType(BichalModExtension::class.java).props

neoForge { gameRuns(project) }

// What RetainUI and other mods depend on: net.bichal.mods:stasis-<minecraft>.
publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            groupId = modProps.modGroup
            artifactId = "stasis-${modProps.currentVersion}"
            version = modProps.modVersion
        }
    }
    repositories {
        // Static Maven tree that CI pushes to gh-pages/maven on v* tags, served at
        // https://bichal.github.io/StasisAPI/maven.
        maven {
            name = "GitHubPages"
            url = uri(rootProject.layout.buildDirectory.dir("publish-repo"))
        }
    }
}
