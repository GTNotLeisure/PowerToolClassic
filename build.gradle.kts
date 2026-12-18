
plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

sourceSets.test {
    compileClasspath += sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().compileClasspath
}

tasks.test {
    useJUnitPlatform()
}

val bench: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().output + sourceSets.main.get().runtimeClasspath
}

configurations[bench.annotationProcessorConfigurationName].extendsFrom(configurations.annotationProcessor.get())

if (providers.gradleProperty("ptcBench").isPresent) {
    tasks.withType<JavaExec>().matching { it.name.startsWith("runClient") }.configureEach {
        dependsOn(bench.classesTaskName)
        classpath(bench.output)
        if (providers.gradleProperty("ptcBenchProfile").isPresent) {
            jvmArgs("-XX:StartFlightRecording=filename=ptc_bench.jfr,settings=profile")
        }
    }
}
