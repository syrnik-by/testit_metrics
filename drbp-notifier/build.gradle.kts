import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.gradle.jvm.tasks.Jar

plugins {
    kotlin("jvm") version "1.6.10"
    java
    id("com.github.gmazzo.buildconfig") version "3.0.1"
}

repositories {
    // for internal release dependencies
    maven("https://nexus-internal.headoffice.psbank.local/repository/retail_mobile_release/")
    maven("https://nexus-internal.headoffice.psbank.local/repository/uicomponents-msb-maven-hosted/")
    // External
    maven("https://nexus-external/repository/maven-public/")
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.3.2")
    implementation("com.squareup.okhttp3:okhttp:3.14.4")
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.googlecode.json-simple:json-simple:1.1.1")
    implementation("org.apache.httpcomponents:httpmime:4.5.5")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.5.2")
    implementation("ru.psbank.notifier:express-notifier:1.1.0")
    implementation("org.jsoup:jsoup:1.14.3")
    implementation(kotlin("stdlib-jdk8"))
}

buildConfig {
    val molniya_bot_token: String? by project
    val pr_access_key: String? by project

    packageName("notifier")

    buildConfigField("String", "MOLNIYA_BOT_TOKEN", molniya_bot_token ?: "\"\"")
    buildConfigField("String", "PR_ACCESS_KEY", pr_access_key ?: "\"\"")
}

val fatJar = task("fatJar", type = Jar::class) {
    manifest {
        attributes["Main-Class"] = "notifier.MainKt"
    }
    from(configurations.runtimeClasspath.get().map { if (it.isDirectory) it else zipTree(it) })
    with(tasks.jar.get() as CopySpec)
}

tasks{
    withType<KotlinCompile> {
        kotlinOptions.jvmTarget = "1.8"
    }
    withType<Jar> {
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    }
    "build" {
        dependsOn(fatJar)
    }
}
val compileKotlin: KotlinCompile by tasks
compileKotlin.kotlinOptions {
    jvmTarget = "1.8"
}
val compileTestKotlin: KotlinCompile by tasks
compileTestKotlin.kotlinOptions {
    jvmTarget = "1.8"
}
