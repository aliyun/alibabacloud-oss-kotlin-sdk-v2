import java.io.File

plugins {
    kotlin("multiplatform") version "2.2.21-1.1.0-07"
}

val konanDependencies = File(System.getProperty("user.home"), ".konan/dependencies")

val compileCurlStub by tasks.registering {
    dependsOn("compileKotlinOhosArm64")
    val out = layout.buildDirectory.file("native/curl_ws_stub.o")
    inputs.file("native/curl_ws_stub.c")
    outputs.file(out)
    doLast {
        val clang = konanDependencies.listFiles()
            ?.firstNotNullOfOrNull { dir -> dir.resolve("bin/clang.exe").takeIf(File::isFile) }
            ?: error("clang.exe not found under $konanDependencies")
        val sysroot = konanDependencies.listFiles()
            ?.firstOrNull { it.isDirectory && it.name.startsWith("sysroot-ohos-aarch64-") }
            ?: error("Harmony sysroot not found under $konanDependencies")
        val objectFile = out.get().asFile
        objectFile.parentFile.mkdirs()
        exec {
            commandLine(
                clang.absolutePath,
                "--target=aarch64-linux-ohos",
                "--sysroot=${sysroot.absolutePath}",
                "-fPIC",
                "-c",
                file("native/curl_ws_stub.c").absolutePath,
                "-o",
                objectFile.absolutePath,
            )
        }
    }
}

// The Harmony Kotlin plugin and its republished libraries (coroutines, ktor, kotlinx-io)
// publish ohos_arm64 but not js or wasmJs. This build compiles only ohosArm64 so the
// main multiplatform build can keep the official Kotlin plugin and its JS/Wasm targets.
// Shared sources stay in oss-sdk; this project only supplies the Harmony toolchain.

val sdkDir = rootDir.resolve("../oss-sdk")

val generateVersionSource by tasks.registering {
    val sdkVersion = "0.4.0"
    val outputDir = layout.buildDirectory.dir("generated/kotlin")
    inputs.property("sdkVersion", sdkVersion)
    outputs.dir(outputDir)
    doLast {
        val file = outputDir.get().file("com/aliyun/kotlin/sdk/service/oss2/Version.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package com.aliyun.kotlin.sdk.service.oss2

            internal const val SDK_VERSION = "$sdkVersion"
            """.trimIndent() + "\n",
        )
    }
}

kotlin {
    explicitApi()

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    ohosArm64 {
        binaries.sharedLib {
            baseName = "oss"
            linkerOpts += layout.buildDirectory.file("native/curl_ws_stub.o").get().asFile.absolutePath
        }
    }

    sourceSets {
        all {
            languageSettings {
                progressiveMode = true
            }
        }

        val commonMain by getting {
            kotlin.setSrcDirs(listOf(sdkDir.resolve("src/commonMain/kotlin")))
            kotlin.srcDir(generateVersionSource)
            dependencies {
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2-1.1.0-02")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.9.1-1.1.0-02")
                implementation("org.jetbrains.kotlinx:kotlinx-io-core:0.9.0-1.1.0-02")
                implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1-1.1.0-02")
            }
        }

        // nonJvm sources, except the kotlincrypto hash actuals. The Harmony republish of
        // kotlincrypto has md/sha1/sha2 and no hmac artifact, so those three actuals live
        // in ohosArm64Main.
        val nonJvmMain by creating {
            dependsOn(commonMain)
            kotlin.setSrcDirs(listOf(sdkDir.resolve("src/nonJvmCommonMain/kotlin")))
            kotlin.exclude("**/hash/Md5Impl.kt")
            kotlin.exclude("**/hash/Sha1Impl.kt")
            kotlin.exclude("**/hash/Sha256Impl.kt")
            dependencies {
                implementation("io.ktor:ktor-client-core:3.3.3-1.1.0-02")
            }
        }

        val ohosArm64Main by getting {
            dependsOn(nonJvmMain)
            kotlin.setSrcDirs(listOf(sdkDir.resolve("src/ohosArm64Main/kotlin")))
            dependencies {
                implementation("io.ktor:ktor-client-curl:3.3.3-1.1.0-02")
                implementation("org.kotlincrypto.hash:md:0.8.0-0.3.0")
                implementation("org.kotlincrypto.hash:sha1:0.8.0-0.3.0")
                implementation("org.kotlincrypto.hash:sha2:0.8.0-0.3.0")
            }
        }
    }
}

tasks.named("linkDebugSharedOhosArm64") {
    dependsOn(compileCurlStub)
}
