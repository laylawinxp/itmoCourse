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

tasks.test {
    useJUnitPlatform()
    System.getProperties().forEach { key, value ->
        if (key.toString().startsWith("selenide.")) {
            systemProperty(key.toString(), value.toString())
        }
    }
    dependsOn("apiTest", "uiTest")
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    reports {
        xml.required.set(true)
        html.required.set(true)
        csv.required.set(false)
    }
    executionData.setFrom(
        fileTree(layout.buildDirectory.dir("jacoco")).include("**/*.exec")
    )
}

tasks.register<Test>("apiTest") {
    group = "verification"
    description = "Runs API tests."
    useJUnitPlatform {
        includeTags("api")
        exclude("**/RunCucumberTest*")
    }
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    finalizedBy(tasks.jacocoTestReport)
}

tasks.register<Test>("uiTest") {
    group = "verification"
    description = "Runs UI tests."
    useJUnitPlatform {
        includeTags("ui")
    }
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    finalizedBy(tasks.jacocoTestReport)
}

tasks.test {
    useJUnitPlatform()
    finalizedBy(tasks.jacocoTestReport)
}