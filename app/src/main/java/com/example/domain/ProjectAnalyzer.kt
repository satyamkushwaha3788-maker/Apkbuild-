package com.example.domain

import com.example.data.local.ProjectFileEntity
import org.json.JSONObject

data class StaticIssue(
    val severity: String, // ERROR, WARNING, INFO
    val filePath: String,
    val line: Int,
    val title: String,
    val detail: String
)

data class ProjectAnalysis(
    val projectType: String,
    val primaryLanguage: String,
    val outputSupport: String,
    val canBuildWebZip: Boolean,
    val canGenerateApkDirectlyOnDevice: Boolean,
    val apkGuidance: String,
    val languagesBreakdown: Map<String, Int>,
    val dependencies: List<String>,
    val missingFiles: List<String>,
    val issues: List<StaticIssue>,
    val totalLines: Int,
    val totalBytes: Long
)

object ProjectAnalyzer {

    val SUPPORTED_EXTENSIONS = setOf(
        "zip", "html", "htm", "css", "js", "mjs", "cjs", "ts", "tsx", "jsx", "json", "xml",
        "java", "kt", "kts", "py", "c", "cpp", "h", "hpp", "cs", "php", "rb", "go", "rs",
        "dart", "yaml", "yml", "gradle", "sql", "md", "txt", "sh", "properties", "toml",
        "svg", "env", "gitignore", "pro"
    )

    fun detectFileLanguage(path: String): String {
        val ext = path.substringAfterLast('.', "").lowercase()
        val name = path.substringAfterLast('/').lowercase()
        return when {
            name == "dockerfile" -> "Dockerfile"
            name == "makefile" -> "Makefile"
            name.endsWith(".gradle.kts") -> "Gradle (Kotlin)"
            name.endsWith(".gradle") -> "Gradle"
            ext == "html" || ext == "htm" -> "HTML"
            ext == "css" -> "CSS"
            ext == "js" || ext == "mjs" || ext == "cjs" -> "JavaScript"
            ext == "jsx" -> "JSX"
            ext == "ts" -> "TypeScript"
            ext == "tsx" -> "TSX"
            ext == "json" -> "JSON"
            ext == "xml" -> "XML"
            ext == "kt" || ext == "kts" -> "Kotlin"
            ext == "java" -> "Java"
            ext == "dart" -> "Dart"
            ext == "py" -> "Python"
            ext == "c" || ext == "h" -> "C"
            ext == "cpp" || ext == "hpp" -> "C++"
            ext == "cs" -> "C#"
            ext == "php" -> "PHP"
            ext == "rb" -> "Ruby"
            ext == "go" -> "Go"
            ext == "rs" -> "Rust"
            ext == "sql" -> "SQL"
            ext == "sh" -> "Shell"
            ext == "yaml" || ext == "yml" -> "YAML"
            ext == "toml" -> "TOML"
            ext == "md" -> "Markdown"
            ext == "svg" -> "SVG"
            else -> "Text"
        }
    }

    fun isSupportedFile(fileName: String): Boolean {
        val lower = fileName.lowercase()
        if (lower in setOf("dockerfile", "makefile", "readme", "license", ".gitignore")) return true
        val ext = lower.substringAfterLast('.', "")
        return ext in SUPPORTED_EXTENSIONS
    }

    fun analyze(files: List<ProjectFileEntity>): ProjectAnalysis {
        if (files.isEmpty()) {
            return ProjectAnalysis(
                projectType = "OTHER",
                primaryLanguage = "Empty",
                outputSupport = "Add or generate files first",
                canBuildWebZip = false,
                canGenerateApkDirectlyOnDevice = false,
                apkGuidance = "Add project files before running a build or validation.",
                languagesBreakdown = emptyMap(),
                dependencies = emptyList(),
                missingFiles = listOf("Project has no source files yet."),
                issues = emptyList(),
                totalLines = 0,
                totalBytes = 0L
            )
        }

        val paths = files.map { it.path.lowercase() }
        val langCounts = mutableMapOf<String, Int>()
        var totalLines = 0
        var totalBytes = 0L

        files.forEach { file ->
            val lang = file.language.ifBlank { detectFileLanguage(file.path) }
            langCounts[lang] = (langCounts[lang] ?: 0) + 1
            totalLines += file.content.lines().size
            totalBytes += file.sizeBytes
        }

        val hasPubspec = paths.any { it.endsWith("pubspec.yaml") }
        val hasManifest = paths.any { it.endsWith("androidmanifest.xml") }
        val hasGradle = paths.any { it.endsWith("build.gradle.kts") || it.endsWith("build.gradle") }
        val hasKotlin = paths.any { it.endsWith(".kt") }
        val hasJava = paths.any { it.endsWith(".java") }
        val hasPackageJson = paths.any { it.endsWith("package.json") }
        val hasReactNative = files.any {
            it.path.endsWith("package.json", true) &&
                it.content.contains("react-native")
        }
        val hasHtml = paths.any { it.endsWith(".html") || it.endsWith(".htm") }
        val hasJsOrCss = paths.any { it.endsWith(".js") || it.endsWith(".jsx") || it.endsWith(".ts") || it.endsWith(".tsx") || it.endsWith(".css") }
        val hasPython = paths.any { it.endsWith(".py") }
        val hasCpp = paths.any { it.endsWith(".cpp") || it.endsWith(".c") }

        val projectType = when {
            hasPubspec -> "FLUTTER"
            hasReactNative -> "REACT_NATIVE"
            (hasManifest || hasGradle) && hasKotlin -> "ANDROID_KOTLIN"
            (hasManifest || hasGradle) && hasJava -> "ANDROID_JAVA"
            hasManifest || hasGradle -> "ANDROID_KOTLIN"
            hasHtml || (hasPackageJson && hasJsOrCss) -> "WEB"
            hasPackageJson -> "NODE"
            hasPython -> "PYTHON"
            hasCpp -> "CPP"
            hasJsOrCss -> "WEB"
            else -> "OTHER"
        }

        val primaryLanguage = langCounts.entries
            .maxByOrNull { it.value }
            ?.key ?: "Text"

        val canBuildWebZip = projectType == "WEB" || hasHtml
        val outputSupport = when (projectType) {
            "WEB" -> "Live Preview + Web Build ZIP"
            "ANDROID_KOTLIN", "ANDROID_JAVA" -> "Static Check + Termux APK Script + Source ZIP"
            "FLUTTER" -> "Static Check + Termux Flutter APK Script + Source ZIP"
            "REACT_NATIVE" -> "Static Check + Termux RN Build Script + Source ZIP"
            "PYTHON" -> "Python Package ZIP + Termux Run Script"
            "CPP" -> "Source ZIP + Termux GCC/Clang Script"
            "NODE" -> "Source ZIP + Termux Node Script"
            else -> "Source ZIP Export"
        }

        val apkGuidance = when (projectType) {
            "ANDROID_KOTLIN", "ANDROID_JAVA" ->
                "On-device phones cannot run full Android Gradle compilation directly inside this sandbox. Export the Source ZIP and run the generated Termux build script or open in Android Studio / CI to compile a signed APK/AAB."
            "FLUTTER" ->
                "Flutter APK compilation requires the Flutter SDK and Android SDK. Use the generated Termux / desktop build guide and exported Source ZIP."
            "REACT_NATIVE" ->
                "React Native requires Node.js, Metro, Gradle, and the Android SDK to produce an APK/AAB."
            "WEB" ->
                "This is a web project. It builds directly into a real deployable Web Build ZIP and live sandboxed preview on your phone. Wrapping it as an APK requires Capacitor/Cordova or a WebView wrapper."
            else ->
                "$primaryLanguage projects cannot directly produce an Android APK without a compatible Android framework or wrapper configuration."
        }

        val missingFiles = detectMissingFiles(projectType, paths)
        val dependencies = extractDependencies(files)
        val issues = validateFiles(files, missingFiles)

        return ProjectAnalysis(
            projectType = projectType,
            primaryLanguage = primaryLanguage,
            outputSupport = outputSupport,
            canBuildWebZip = canBuildWebZip,
            canGenerateApkDirectlyOnDevice = false,
            apkGuidance = apkGuidance,
            languagesBreakdown = langCounts.entries.sortedByDescending { it.value }.associate { it.key to it.value },
            dependencies = dependencies,
            missingFiles = missingFiles,
            issues = issues,
            totalLines = totalLines,
            totalBytes = totalBytes
        )
    }

    private fun detectMissingFiles(type: String, lowerPaths: List<String>): List<String> {
        val missing = mutableListOf<String>()
        when (type) {
            "WEB" -> {
                if (lowerPaths.none { it.endsWith("index.html") }) {
                    missing += "index.html (entry point recommended for live preview & static hosting)"
                }
            }
            "ANDROID_KOTLIN", "ANDROID_JAVA" -> {
                if (lowerPaths.none { it.endsWith("androidmanifest.xml") }) {
                    missing += "AndroidManifest.xml"
                }
                if (lowerPaths.none { it.endsWith("build.gradle.kts") || it.endsWith("build.gradle") }) {
                    missing += "build.gradle.kts / build.gradle"
                }
                if (lowerPaths.none { it.endsWith("settings.gradle.kts") || it.endsWith("settings.gradle") }) {
                    missing += "settings.gradle.kts / settings.gradle"
                }
            }
            "FLUTTER" -> {
                if (lowerPaths.none { it.endsWith("pubspec.yaml") }) missing += "pubspec.yaml"
                if (lowerPaths.none { it.endsWith("lib/main.dart") || it.endsWith("main.dart") }) {
                    missing += "lib/main.dart"
                }
            }
            "REACT_NATIVE" -> {
                if (lowerPaths.none { it.endsWith("package.json") }) missing += "package.json"
                if (lowerPaths.none { it.endsWith("androidmanifest.xml") }) {
                    missing += "android/app/src/main/AndroidManifest.xml"
                }
            }
        }
        return missing
    }

    private fun extractDependencies(files: List<ProjectFileEntity>): List<String> {
        val deps = linkedSetOf<String>()
        files.forEach { file ->
            val lower = file.path.lowercase()
            when {
                lower.endsWith("package.json") -> {
                    runCatching {
                        val json = JSONObject(file.content)
                        json.optJSONObject("dependencies")?.keys()?.forEach { deps += "$it (npm)" }
                        json.optJSONObject("devDependencies")?.keys()?.forEach { deps += "$it (dev)" }
                    }
                }
                lower.endsWith("build.gradle.kts") || lower.endsWith("build.gradle") -> {
                    val regex = Regex("""(?:implementation|api|kapt|ksp)\s*\(?\s*["']([^"']+)["']""")
                    regex.findAll(file.content).forEach { deps += it.groupValues[1] }
                }
                lower.endsWith("pubspec.yaml") -> {
                    val depBlock = file.content.lines()
                    var inDeps = false
                    depBlock.forEach { line ->
                        if (line.trim() == "dependencies:") inDeps = true
                        else if (inDeps && line.isNotBlank() && !line.startsWith(" ") && !line.startsWith("\t")) {
                            inDeps = false
                        } else if (inDeps && line.trim().contains(":") && !line.trim().startsWith("#")) {
                            val key = line.trim().substringBefore(":").trim()
                            if (key != "sdk" && key != "flutter" && key.isNotBlank()) deps += "$key (pub)"
                        }
                    }
                }
                lower.endsWith("requirements.txt") -> {
                    file.content.lines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && !it.startsWith("#") }
                        .forEach { deps += "$it (pip)" }
                }
            }
        }
        return deps.take(40)
    }

    fun validateFiles(files: List<ProjectFileEntity>, missingFiles: List<String> = emptyList()): List<StaticIssue> {
        val issues = mutableListOf<StaticIssue>()

        missingFiles.forEach { missing ->
            issues += StaticIssue(
                severity = "WARNING",
                filePath = missing.substringBefore(" "),
                line = 1,
                title = "Missing project file",
                detail = "Expected $missing for complete build compatibility."
            )
        }

        files.forEach { file ->
            val ext = file.path.substringAfterLast('.', "").lowercase()
            val content = file.content

            // 1. Real JSON syntax check
            if (ext == "json" && content.isNotBlank()) {
                try {
                    val trimmed = content.trim()
                    if (trimmed.startsWith("[")) org.json.JSONArray(trimmed)
                    else JSONObject(trimmed)
                } catch (e: Exception) {
                    val line = extractJsonErrorLine(content, e.message.orEmpty())
                    issues += StaticIssue(
                        severity = "ERROR",
                        filePath = file.path,
                        line = line,
                        title = "Invalid JSON syntax",
                        detail = e.message ?: "JSON could not be parsed."
                    )
                }
            }

            // 2. Real brace balance check for C-family / JS / Kotlin / Java / Dart / CSS
            if (ext in setOf("js", "jsx", "ts", "tsx", "kt", "java", "dart", "css", "c", "cpp", "go", "rs", "php")) {
                checkBalancedBraces(file.path, content)?.let { issues += it }
            }

            // 3. HTML basic structure checks
            if (ext == "html" || ext == "htm") {
                val lower = content.lowercase()
                if (!lower.contains("<html") && !lower.contains("<!doctype")) {
                    issues += StaticIssue(
                        severity = "WARNING",
                        filePath = file.path,
                        line = 1,
                        title = "Missing HTML document header",
                        detail = "Add <!DOCTYPE html> and <html> root tags for standards-mode rendering."
                    )
                }
                val openScripts = Regex("<script\\b", RegexOption.IGNORE_CASE).findAll(content).count()
                val closeScripts = Regex("</script>", RegexOption.IGNORE_CASE).findAll(content).count()
                if (openScripts != closeScripts) {
                    val line = content.lines().indexOfFirst { it.contains("<script", true) }.coerceAtLeast(0) + 1
                    issues += StaticIssue(
                        severity = "ERROR",
                        filePath = file.path,
                        line = line,
                        title = "Unclosed <script> tag",
                        detail = "Found $openScripts <script> opening tags and $closeScripts </script> closing tags."
                    )
                }
                val openStyles = Regex("<style\\b", RegexOption.IGNORE_CASE).findAll(content).count()
                val closeStyles = Regex("</style>", RegexOption.IGNORE_CASE).findAll(content).count()
                if (openStyles != closeStyles) {
                    val line = content.lines().indexOfFirst { it.contains("<style", true) }.coerceAtLeast(0) + 1
                    issues += StaticIssue(
                        severity = "ERROR",
                        filePath = file.path,
                        line = line,
                        title = "Unclosed <style> tag",
                        detail = "Found $openStyles <style> opening tags and $closeStyles </style> closing tags."
                    )
                }
            }

            // 4. Lightweight security hygiene scan
            val secretRegex = Regex("""(?i)(AIza[0-9A-Za-z\-_]{35}|sk-[a-zA-Z0-9]{20,}|ghp_[a-zA-Z0-9]{20,})""")
            content.lines().forEachIndexed { idx, line ->
                if (secretRegex.containsMatchIn(line)) {
                    issues += StaticIssue(
                        severity = "WARNING",
                        filePath = file.path,
                        line = idx + 1,
                        title = "Possible hardcoded secret",
                        detail = "Detected an API key or token pattern. Move secrets to environment variables."
                    )
                }
                if (ext in setOf("js", "jsx", "ts", "tsx", "html") && line.contains("eval(")) {
                    issues += StaticIssue(
                        severity = "WARNING",
                        filePath = file.path,
                        line = idx + 1,
                        title = "Unsafe eval() usage",
                        detail = "eval() can introduce code injection vulnerabilities."
                    )
                }
            }
        }
        return issues
    }

    private fun extractJsonErrorLine(content: String, msg: String): Int {
        val posMatch = Regex("""character\s+(\d+)""").find(msg)
        val pos = posMatch?.groupValues?.get(1)?.toIntOrNull() ?: return 1
        return content.take(pos.coerceAtMost(content.length)).count { it == '\n' } + 1
    }

    private fun checkBalancedBraces(path: String, content: String): StaticIssue? {
        var braceBalance = 0
        var lastOpenLine = 1
        var inSingle = false
        var inDouble = false
        var inLineComment = false
        var inBlockComment = false
        var line = 1
        var i = 0
        while (i < content.length) {
            val c = content[i]
            val next = if (i + 1 < content.length) content[i + 1] else '\u0000'
            when {
                inLineComment -> {
                    if (c == '\n') {
                        inLineComment = false
                        line++
                    }
                }
                inBlockComment -> {
                    if (c == '\n') line++
                    if (c == '*' && next == '/') {
                        inBlockComment = false
                        i++
                    }
                }
                inSingle -> {
                    if (c == '\\') i++
                    else if (c == '\'') inSingle = false
                    else if (c == '\n') line++
                }
                inDouble -> {
                    if (c == '\\') i++
                    else if (c == '"') inDouble = false
                    else if (c == '\n') line++
                }
                else -> when {
                    c == '\n' -> line++
                    c == '/' && next == '/' -> {
                        inLineComment = true
                        i++
                    }
                    c == '/' && next == '*' -> {
                        inBlockComment = true
                        i++
                    }
                    c == '\'' -> inSingle = true
                    c == '"' -> inDouble = true
                    c == '{' -> {
                        braceBalance++
                        lastOpenLine = line
                    }
                    c == '}' -> {
                        braceBalance--
                        if (braceBalance < 0) {
                            return StaticIssue(
                                severity = "ERROR",
                                filePath = path,
                                line = line,
                                title = "Unexpected closing brace '}'",
                                detail = "Extra '}' found without a matching opening '{'."
                            )
                        }
                    }
                }
            }
            i++
        }
        return if (braceBalance > 0) {
            StaticIssue(
                severity = "ERROR",
                filePath = path,
                line = lastOpenLine,
                title = "Unclosed brace '{'",
                detail = "$braceBalance opening brace(s) are missing matching '}' closing braces."
            )
        } else null
    }

    fun extractPackageName(files: List<ProjectFileEntity>): String {
        val manifest = files.firstOrNull { it.path.endsWith("AndroidManifest.xml", true) }
        val gradle = files.firstOrNull {
            it.path.endsWith("build.gradle.kts", true) || it.path.endsWith("build.gradle", true)
        }
        gradle?.let { file ->
            Regex("""applicationId\s*=?\s*["']([^"']+)["']""").find(file.content)?.let {
                return it.groupValues[1]
            }
            Regex("""namespace\s*=?\s*["']([^"']+)["']""").find(file.content)?.let {
                return it.groupValues[1]
            }
        }
        manifest?.let { file ->
            Regex("""package\s*=\s*["']([^"']+)["']""").find(file.content)?.let {
                return it.groupValues[1]
            }
        }
        return ""
    }
}
