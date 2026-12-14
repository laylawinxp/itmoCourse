plugins {
    id("java")
    id("io.qameta.allure") version "2.11.2"
    jacoco
}

group = "org.example"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine")
    testImplementation("org.junit.jupiter:junit-jupiter-api")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    testImplementation("org.slf4j:slf4j-simple:2.0.9")
    testImplementation("com.codeborne:selenide:7.2.2")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()

    System.getProperties().forEach { key, value ->
        if (key.toString().startsWith("selenide.")) {
            systemProperty(key.toString(), value.toString())
        }
    }

    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStandardStreams = true
    }

    extensions.configure<JacocoTaskExtension> {
        setDestinationFile(layout.buildDirectory.file("jacoco/${name}.exec").get().asFile)
    }

    reports {
        junitXml.required.set(true)
        junitXml.outputLocation.set(layout.buildDirectory.dir("test-results/${name}"))
        html.required.set(true)
    }

    finalizedBy(tasks.named("jacocoTestReport"))
}

tasks.test {
    description = "Runs all tests."
}

tasks.register<Test>("uiTest") {
    group = "verification"
    description = "Runs UI tests."
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform {
        includeTags("ui")
    }
}

tasks.register<Test>("apiTest") {
    group = "verification"
    description = "Runs API tests."
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform {
        includeTags("api")
    }
}

tasks.jacocoTestReport {
    dependsOn(tasks.withType<Test>())
    reports {
        xml.required.set(true)
        html.required.set(true)
        csv.required.set(false)
    }
    executionData.setFrom(
        fileTree(layout.buildDirectory.dir("jacoco")).include("**/*.exec")
    )
}

tasks.register("allureReportClean") {
    group = "verification"
    description = "Generates Allure report."
    dependsOn("allureReport")
}