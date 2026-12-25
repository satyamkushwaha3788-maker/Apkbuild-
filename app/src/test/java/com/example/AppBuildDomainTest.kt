package com.example

import com.example.data.local.ProjectFileEntity
import com.example.domain.ArchiveManager
import com.example.domain.GitHubImporter
import com.example.domain.ProjectAnalyzer
import com.example.domain.TermuxScriptGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AppBuildDomainTest {

    @Test
    fun zipSlipPathsAreRejected() {
        assertNull(ArchiveManager.sanitizeEntryPath("../../etc/passwd"))
        assertNull(ArchiveManager.sanitizeEntryPath("folder/../secret.txt"))
        assertNull(ArchiveManager.sanitizeEntryPath("C:\\Windows\\system32"))
        assertEquals("src/main/index.html", ArchiveManager.sanitizeEntryPath("src\\main\\index.html"))
    }

    @Test
    fun githubUrlParserAllowsOnlyValidGitHubRepos() {
        assertEquals("openai" to "openai-node", GitHubImporter.parseRepoUrl("https://github.com/openai/openai-node.git"))
        assertEquals("google" to "compose-samples", GitHubImporter.parseRepoUrl("google/compose-samples"))
        assertNull(GitHubImporter.parseRepoUrl("https://evil.example.com/owner/repo"))
        assertNull(GitHubImporter.parseRepoUrl("http://127.0.0.1/admin"))
    }

    @Test
    fun analyzerDetectsWebAndroidFlutterAndSyntaxErrors() {
        val webFiles = listOf(
            ProjectFileEntity(1, 1, "index.html", "<!DOCTYPE html><html><script>console.log(1)</html>", "HTML", 48),
            ProjectFileEntity(2, 1, "app.js", "function broken() {\n  console.log('hi')", "JavaScript", 40)
        )
        val webAnalysis = ProjectAnalyzer.analyze(webFiles)
        assertEquals("WEB", webAnalysis.projectType)
        assertTrue(webAnalysis.canBuildWebZip)
        assertTrue(webAnalysis.issues.any { it.severity == "ERROR" && it.filePath == "index.html" })
        assertTrue(webAnalysis.issues.any { it.severity == "ERROR" && it.filePath == "app.js" })

        val androidFiles = listOf(
            ProjectFileEntity(3, 2, "app/src/main/AndroidManifest.xml", "<manifest package=\"com.demo.app\"/>", "XML", 35),
            ProjectFileEntity(4, 2, "app/src/main/MainActivity.kt", "class MainActivity {}", "Kotlin", 21),
            ProjectFileEntity(5, 2, "app/build.gradle.kts", "dependencies { implementation(\"androidx.core:core-ktx:1.12.0\") }", "Gradle (Kotlin)", 64)
        )
        val androidAnalysis = ProjectAnalyzer.analyze(androidFiles)
        assertEquals("ANDROID_KOTLIN", androidAnalysis.projectType)
        assertFalse(androidAnalysis.canGenerateApkDirectlyOnDevice)
        assertTrue(androidAnalysis.dependencies.any { it.contains("core-ktx") })
        assertEquals("com.demo.app", ProjectAnalyzer.extractPackageName(androidFiles))

        val flutterFiles = listOf(
            ProjectFileEntity(6, 3, "pubspec.yaml", "name: demo\ndependencies:\n  http: ^1.2.0\n", "YAML", 40),
            ProjectFileEntity(7, 3, "lib/main.dart", "void main() {}", "Dart", 14)
        )
        assertEquals("FLUTTER", ProjectAnalyzer.analyze(flutterFiles).projectType)
    }

    @Test
    fun zipExtractionStripsRootFolderAndSkipsUnsafeEntries() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("repo-main/index.html"))
            zos.write("<!DOCTYPE html><html><body>Hi</body></html>".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("../evil.sh"))
            zos.write("rm -rf /".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("repo-main/binary.exe"))
            zos.write(byteArrayOf(0, 1, 2, 3))
            zos.closeEntry()
        }
        val report = ArchiveManager.extractZip(ByteArrayInputStream(baos.toByteArray()))
        assertEquals(1, report.files.size)
        assertEquals("index.html", report.files.first().path)
        assertTrue(report.skippedUnsupported.any { it.contains("evil.sh") })
        assertTrue(report.skippedUnsupported.any { it.contains("binary.exe") })
    }

    @Test
    fun termuxScriptGeneratorProducesValidTargetCommands() {
        val wf = TermuxScriptGenerator.generate("My Flutter App", "FLUTTER")
        assertTrue(wf.buildCommands.contains("flutter build apk"))
        assertNotNull(wf.scriptContent)
    }
}
