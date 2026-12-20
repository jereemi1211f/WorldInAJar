@file:Suppress("UnstableApiUsage")

plugins {
	alias(libs.plugins.fabric.loom)
}

val modVersion: String by project
val mavenGroup: String by project
val modId: String by project

base.archivesName = modId
version = modVersion
group = mavenGroup

repositories {
	mavenCentral()
}

dependencies {
	minecraft(libs.minecraft)
	implementation(libs.fabric.loader)
	implementation(libs.fabric.api)
}

tasks.processResources {
	inputs.property("version", version)
	
	filesMatching("fabric.mod.json") {
		expand("group" to mavenGroup, "id" to modId, "version" to version)
	}
}

tasks.withType<JavaCompile> {
	options.encoding = "UTF-8"
	options.release.set(25)
	options.compilerArgs.addAll(listOf("-Xmaxerrs", "1000"))
}

loom {
	accessWidenerPath.set(file("src/main/resources/$modId.accesswidener"))
}

fabricApi {
	configureDataGeneration()
	configureTests {
		eula.set(true)
		clearRunDirectory.set(true)
		username.set("Player0")
	}
}

java {
	sourceCompatibility = JavaVersion.VERSION_25
	targetCompatibility = JavaVersion.VERSION_25
	withSourcesJar()
}

tasks.withType<AbstractArchiveTask> {
	from("COPYING") {
		rename { "${it}_${modId}" }
	}
	
	from("COPYING.LESSER") {
		rename { "${it}_${modId}" }
	}
}
