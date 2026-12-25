package com.example.domain

import android.content.Context
import android.content.Intent

data class TermuxWorkflow(
    val title: String,
    val requiredPackages: List<String>,
    val setupCommands: String,
    val buildCommands: String,
    val expectedOutputPath: String,
    val scriptContent: String
)

object TermuxScriptGenerator {

    fun generate(projectName: String, projectType: String): TermuxWorkflow {
        val folder = projectName.lowercase().replace(Regex("""[^a-z0-9_-]"""), "_").ifBlank { "app_project" }
        return when (projectType) {
            "FLUTTER" -> {
                val setup = """
                    pkg update && pkg upgrade -y
                    pkg install -y git curl unzip openjdk-17 clang cmake ninja-build
                    termux-setup-storage
                """.trimIndent()
                val build = """
                    unzip ~/storage/downloads/${folder}.zip -d ~/$folder
                    cd ~/$folder
                    flutter pub get
                    flutter build apk --release
                """.trimIndent()
                TermuxWorkflow(
                    title = "Flutter Android APK (Termux / Local Linux)",
                    requiredPackages = listOf("openjdk-17", "git", "unzip", "Flutter SDK", "Android SDK Command-Line Tools"),
                    setupCommands = setup,
                    buildCommands = build,
                    expectedOutputPath = "~/$folder/build/app/outputs/flutter-apk/app-release.apk",
                    scriptContent = buildScriptHeader(projectName, setup, build, "build/app/outputs/flutter-apk/app-release.apk")
                )
            }
            "REACT_NATIVE" -> {
                val setup = """
                    pkg update && pkg upgrade -y
                    pkg install -y nodejs-lts openjdk-17 unzip git
                    termux-setup-storage
                """.trimIndent()
                val build = """
                    unzip ~/storage/downloads/${folder}.zip -d ~/$folder
                    cd ~/$folder
                    npm install
                    cd android && chmod +x gradlew
                    ./gradlew assembleRelease
                """.trimIndent()
                TermuxWorkflow(
                    title = "React Native Android APK (Termux / Local)",
                    requiredPackages = listOf("nodejs-lts", "openjdk-17", "unzip", "Android SDK"),
                    setupCommands = setup,
                    buildCommands = build,
                    expectedOutputPath = "~/$folder/android/app/build/outputs/apk/release/app-release.apk",
                    scriptContent = buildScriptHeader(projectName, setup, build, "android/app/build/outputs/apk/release/app-release.apk")
                )
            }
            "PYTHON" -> {
                val setup = """
                    pkg update && pkg upgrade -y
                    pkg install -y python unzip
                    termux-setup-storage
                """.trimIndent()
                val build = """
                    unzip ~/storage/downloads/${folder}.zip -d ~/$folder
                    cd ~/$folder
                    [ -f requirements.txt ] && pip install -r requirements.txt
                    python main.py
                """.trimIndent()
                TermuxWorkflow(
                    title = "Python Run & Package (Termux)",
                    requiredPackages = listOf("python", "pip", "unzip"),
                    setupCommands = setup,
                    buildCommands = build,
                    expectedOutputPath = "~/$folder/ (run directly with python)",
                    scriptContent = buildScriptHeader(projectName, setup, build, "python main.py")
                )
            }
            "CPP" -> {
                val setup = """
                    pkg update && pkg upgrade -y
                    pkg install -y clang make unzip
                    termux-setup-storage
                """.trimIndent()
                val build = """
                    unzip ~/storage/downloads/${folder}.zip -d ~/$folder
                    cd ~/$folder
                    clang++ -O2 main.cpp -o app_bin
                    ./app_bin
                """.trimIndent()
                TermuxWorkflow(
                    title = "C / C++ Native Compile (Termux)",
                    requiredPackages = listOf("clang", "make", "unzip"),
                    setupCommands = setup,
                    buildCommands = build,
                    expectedOutputPath = "~/$folder/app_bin",
                    scriptContent = buildScriptHeader(projectName, setup, build, "./app_bin")
                )
            }
            "WEB" -> {
                val setup = """
                    pkg update && pkg upgrade -y
                    pkg install -y nodejs-lts python unzip
                    termux-setup-storage
                """.trimIndent()
                val build = """
                    unzip ~/storage/downloads/${folder}.zip -d ~/$folder
                    cd ~/$folder
                    python -m http.server 8080
                    # Open http://localhost:8080 in your browser
                """.trimIndent()
                TermuxWorkflow(
                    title = "Web Local Preview Server (Termux)",
                    requiredPackages = listOf("python", "nodejs-lts (optional for npm/vite)", "unzip"),
                    setupCommands = setup,
                    buildCommands = build,
                    expectedOutputPath = "http://localhost:8080",
                    scriptContent = buildScriptHeader(projectName, setup, build, "http://localhost:8080")
                )
            }
            else -> {
                val setup = """
                    pkg update && pkg upgrade -y
                    pkg install -y openjdk-17 unzip git wget
                    termux-setup-storage
                    # Ensure ANDROID_HOME points to your Android SDK cmdline-tools
                """.trimIndent()
                val build = """
                    unzip ~/storage/downloads/${folder}.zip -d ~/$folder
                    cd ~/$folder
                    chmod +x gradlew
                    ./gradlew assembleDebug
                """.trimIndent()
                TermuxWorkflow(
                    title = "Android Gradle APK Build (Termux / CI)",
                    requiredPackages = listOf("openjdk-17", "unzip", "git", "Android SDK (platforms + build-tools)"),
                    setupCommands = setup,
                    buildCommands = build,
                    expectedOutputPath = "~/$folder/app/build/outputs/apk/debug/app-debug.apk",
                    scriptContent = buildScriptHeader(projectName, setup, build, "app/build/outputs/apk/debug/app-debug.apk")
                )
            }
        }
    }

    private fun buildScriptHeader(name: String, setup: String, build: String, output: String): String =
        """
            #!/usr/bin/env bash
            set -euo pipefail
            # Generated by App Build — Safe Local Termux Workflow
            # Project: $name
            # Review every command before running. Nothing executes automatically.

            echo "=== Step 1: Install required packages ==="
            $setup

            echo "=== Step 2: Extract & build project ==="
            $build

            echo "=== Expected output: $output ==="
        """.trimIndent()

    fun isTermuxInstalled(context: Context): Boolean =
        context.packageManager.getLaunchIntentForPackage("com.termux") != null

    fun openTermux(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage("com.termux") ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
