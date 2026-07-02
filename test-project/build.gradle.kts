plugins {
    java
    id("io.github.bennofs.service").version("+")
}

dependencies {
    implementation("org.json:json:20200518")
}

repositories {
    // Use jcenter for resolving your dependencies.
    // You can declare any Maven/Ivy/file repository here.
    mavenCentral()
    jcenter()
    maven { url = uri("https://jitpack.io") }
}

val createDirTask by tasks.register("create-dir") {
    outputs.dir("build/example-dir")
    doLast {
        mkdir("build/example-dir")
    }
}

tasks.register<io.github.bennofs.gradle.service.ServiceTask>("example") {
    worker {
        classpath.from(sourceSets.main.get().runtimeClasspath)
        println("depends")
        println(sourceSets["main"].runtimeClasspath.buildDependencies)
        classpath.builtBy.forEach {
            println(it.toString())
        }
        mainClass.set("com.example.WorkerExample")
    }

    watch.from("build/example-trigger")
    watch.from(createDirTask)
}

sourceSets["main"].runtimeClasspath.forEach {
    println(it.toString())
}



