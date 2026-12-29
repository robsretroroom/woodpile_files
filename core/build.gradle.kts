// Everything that touches files: copying, moving, the trash, archives. No Android and no screen in here, so its tests run
// on real files on any computer.
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

// libarchive's Java side comes inside an Android package (.aar). Here only its classes are needed: the app brings the package itself.
val libarchiveAar: Configuration by configurations.creating { isTransitive = false }
val libarchiveClasses by tasks.registering(Copy::class) {
    from({ libarchiveAar.map { zipTree(it) } }) { include("classes.jar"); rename { "libarchive-classes.jar" } }
    into(layout.buildDirectory.dir("libarchive"))
}
val libarchiveJar = files(layout.buildDirectory.file("libarchive/libarchive-classes.jar")).builtBy(libarchiveClasses)

dependencies {
    libarchiveAar("me.zhanghai.android.libarchive:library:1.1.7@aar")
    compileOnly(libarchiveJar)
    testImplementation(libarchiveJar)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    // 7z archives with a password: libarchive can't open them
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("org.tukaani:xz:1.10")
    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    // the same libarchive as in the app, built for this computer by tools/host-libarchive.sh
    val host = providers.environmentVariable("WOODPILE_HOST_LIBS").orElse(rootProject.layout.projectDirectory.dir("build/host").asFile.path)
    systemProperty("java.library.path", host.get())
    systemProperty("woodpile.testdata", rootProject.file("core/src/test/data").path)
    providers.environmentVariable("WOODPILE_SECOND_STORAGE").orNull?.let { systemProperty("woodpile.second", it) }
    providers.environmentVariable("WOODPILE_SMALL_STORAGE").orNull?.let { systemProperty("woodpile.small", it) }
    // names with umlauts and emoji, whatever the computer is set to
    environment("LC_ALL", "C.UTF-8")
    maxParallelForks = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
    maxHeapSize = "1g"
    testLogging { events("passed", "failed", "skipped"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}

/** Stops the build at any call that Android 12 doesn't have: lint looks only at the app, and `core` is plain Kotlin. */
val androidHas by tasks.registering(Exec::class) {
    val classes = sourceSets.main.get().output.classesDirs
    inputs.files(classes); dependsOn(tasks.named("classes"))
    val sdk = providers.environmentVariable("ANDROID_HOME").orElse(providers.environmentVariable("ANDROID_SDK_ROOT")).orElse(provider {
        rootProject.file("local.properties").takeIf { it.exists() }?.readLines()?.firstOrNull { it.startsWith("sdk.dir=") }?.substringAfter('=') ?: throw GradleException("Where is the Android SDK? Set ANDROID_HOME")
    })
    workingDir = rootDir
    val min = 31 // the app's minSdk
    doFirst { commandLine(listOf("python3", "tools/too-new.py", sdk.get() + "/platforms/android-36/data/api-versions.xml", "$min") + classes.files.filter { it.exists() }.map { it.path }) }
    commandLine("python3", "--version")
}
tasks.named("jar") { dependsOn(androidHas) }
tasks.named("test") { dependsOn(androidHas) }
