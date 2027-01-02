plugins {
    // Apply the application plugin to add support for building a CLI application in Java.
    application
}

version = "4.6"

application {
    // Define the main class for the application.
    mainClass = "Mars"
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}


java {
    withJavadocJar()
    withSourcesJar()

    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 8
}

// the names of the parameters show up in the names of the parameterized tests
tasks.named<JavaCompile>("compileTestJava") {
    options.compilerArgs.add("-parameters")
}

tasks.withType<Javadoc>().configureEach {
    options.encoding = "UTF-8"
}

tasks.withType<Jar>().configureEach {
    manifest {
        attributes["Main-Class"] = application.mainClass
        attributes["Class-Path"] = "."
        attributes["Implementation-Title"] = project.name
        attributes["Implementation-Version"] = project.version
    }
}

val unversionedJar = tasks.register<Copy>("unversionedJar") {
    description = "A jar package without its version."
    from(tasks.jar)
    into(layout.buildDirectory.dir("distributions"))
    val fileName = project.name + ".jar"
    rename { fileName }
}

tasks.assemble {
    dependsOn(unversionedJar)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}