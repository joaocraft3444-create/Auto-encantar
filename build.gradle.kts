plugins {
    id("net.fabricmc.fabric-loom") version "1.18-SNAPSHOT"
}

base { archivesName = "auto-encantar" }
version = "1.0.0"

repositories {
    maven("https://maven.meteordev.org/releases")
    maven("https://maven.meteordev.org/snapshots")
}

dependencies {
    minecraft("com.mojang:minecraft:26.3")
    implementation("net.fabricmc:fabric-loader:0.19.5")
    implementation("meteordevelopment:meteor-client:26.3-SNAPSHOT")
}

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(25)) }
}
