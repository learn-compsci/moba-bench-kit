// Engine trial, packaging test for the Java route: libGDX 1.14.2 + LWJGL 3.4.3, one zip per OS with a jlink'd runtime,
// cross-built with Construo. The bundled runtime is JDK 21 because Temurin 24+ no longer ships the jmods Construo needs.
// Compiles with whatever JDK runs Gradle (21 or newer) for release 21. `./gradlew bench` runs the bench kit from source.
import io.github.fourlastor.construo.Target

plugins {
    java
    application
    id("io.github.fourlastor.construo") version "2.4.0"
}
repositories { mavenCentral() }

val gdx = "1.14.2"
val lwjgl = "3.4.3"
configurations.all {
    resolutionStrategy.eachDependency { if (requested.group == "org.lwjgl") useVersion(lwjgl) }
}
dependencies {
    implementation("com.badlogicgames.gdx:gdx:$gdx")
    implementation("com.badlogicgames.gdx:gdx-backend-lwjgl3:$gdx")
    implementation("com.badlogicgames.gdx:gdx-platform:$gdx:natives-desktop")
    for (m in listOf("lwjgl", "lwjgl-glfw", "lwjgl-opengl", "lwjgl-stb", "lwjgl-openal", "lwjgl-jemalloc"))
        for (os in listOf("natives-linux", "natives-windows", "natives-macos-arm64"))
            runtimeOnly("org.lwjgl:$m:$lwjgl:$os")
}
if (JavaVersion.current() < JavaVersion.VERSION_21) throw GradleException("This needs Java 21 or newer; Gradle is running on Java ${JavaVersion.current()}. Install a newer JDK (https://adoptium.net) or point JAVA_HOME at one.")
tasks.withType<JavaCompile> { options.release.set(21) }
sourceSets { main { java { srcDir("../common/src"); srcDir("../render-gdx/src") } } }
application { mainClass.set("trial.pack.PackagedMain") }

val packAssets = tasks.register<Zip>("packAssets") {
    archiveFileName.set("pack.zip"); destinationDirectory.set(layout.buildDirectory.dir("gen"))
    from("../assets/baked") { into("assets/baked") }
    from("../common/shaders") { into("common/shaders") }
}
tasks.processResources { from(packAssets) }
tasks.jar {                                   // one fat jar: the game, libGDX, LWJGL and every OS's natives
    manifest { attributes("Main-Class" to "trial.pack.PackagedMain") }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(configurations.runtimeClasspath.map { cp -> cp.map { if (it.isDirectory) it else zipTree(it) } })
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
}

// The bench kit without the package: runs on the JDK that runs Gradle and writes bench-results.txt beside gradlew.
tasks.register<JavaExec>("bench") {
    group = "application"; description = "Runs the renderer benchmark (low, medium, high) and writes bench-results.txt"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("trial.pack.PackagedMain")
    workingDir = rootDir
    args("kit", rootDir.resolve("bench-results.txt").path)
    jvmArgs("-Xms512m", "-Xmx512m", "-XX:+UseZGC", "--enable-native-access=ALL-UNNAMED")
    if (System.getProperty("os.name").lowercase().contains("mac")) jvmArgs("-XstartOnFirstThread")
}

construo {
    name.set("moba-trial")
    humanName.set("MOBA Trial")
    jdkRoot.set(file("../tools/jdk21"))
    jlink {            // jdeps guesses java.base/jdk.internal.misc (from LWJGL) and jlink rejects it, so list the modules
        guessModulesFromJar.set(false)
        modules.addAll("java.base", "java.logging", "jdk.unsupported", "java.management", "jdk.management")
    }
    roast { vmArgs.addAll("-Xms512m", "-Xmx512m", "--enable-native-access=ALL-UNNAMED") }
    val base = "https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_"
    targets {
        create<Target.Linux>("linuxX64") { architecture.set(Target.Architecture.X86_64); jdkUrl.set(base + "x64_linux_hotspot_21.0.13.1_2.tar.gz") }
        create<Target.MacOs>("macM1") {
            architecture.set(Target.Architecture.AARCH64); jdkUrl.set(base + "aarch64_mac_hotspot_21.0.13.1_2.tar.gz")
            identifier.set("sg.edu.nus.cs2040s.mobatrial"); buildNumber.set("1.0.0"); versionNumber.set("1.0")
        }
        create<Target.Windows>("winX64") { architecture.set(Target.Architecture.X86_64); jdkUrl.set(base + "x64_windows_hotspot_21.0.13.1_2.zip") }
    }
}

// Bench kit: the packaged build plus a double-click script and a note for the machine's owner, one zip per OS, for
// benchmarking on machines that are not ours: ./gradlew benchKitWinX64 benchKitMacM1 benchKitLinuxX64
val eolLf = org.apache.tools.ant.filters.FixCrLfFilter.CrLf.newInstance("lf")
val eolCrLf = org.apache.tools.ant.filters.FixCrLfFilter.CrLf.newInstance("crlf")
for ((target, script) in mapOf("WinX64" to "bench.bat", "MacM1" to "bench.command", "LinuxX64" to "bench.sh")) {
    tasks.register<Zip>("benchKit$target") {
        dependsOn("package$target")
        archiveFileName.set("moba-bench-${target.lowercase()}.zip")
        destinationDirectory.set(layout.buildDirectory.dir("benchkit"))
        into("moba-bench") {
            from(zipTree(layout.buildDirectory.file("construo/dist/moba-trial-${target.replaceFirstChar { it.lowercase() }}.zip")))
            from("kit") {
                include(script, "README-BENCH.txt")
                filter(mapOf("eol" to if (target == "WinX64") eolCrLf else eolLf), org.apache.tools.ant.filters.FixCrLfFilter::class.java)
            }
        }
        // zipTree on a Windows host loses the Unix modes Construo set, so set them again
        eachFile { if (name in setOf("moba-trial", "moba-trial.exe", "jspawnhelper", "jexec", "bench.sh", "bench.command")) permissions { unix("rwxr-xr-x") } }
    }
}
