package com.example.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class GitHubRepoMeta(
    val owner: String,
    val repo: String,
    val description: String,
    val defaultBranch: String,
    val language: String,
    val branches: List<String>,
    val stars: Int
)

data class GitHubImportResult(
    val meta: GitHubRepoMeta,
    val branch: String,
    val report: ExtractionReport
)

object GitHubImporter {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // Strict SSRF protection: only parse valid github.com URLs
    fun parseRepoUrl(rawUrl: String): Pair<String, String>? {
        val raw = rawUrl.trim()
        val hasScheme = raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true)
        val trimmed = raw
            .removePrefix("https://").removePrefix("HTTPS://")
            .removePrefix("http://").removePrefix("HTTP://")
            .removePrefix("www.").removePrefix("WWW.")
        val cleaned = when {
            trimmed.startsWith("github.com/", ignoreCase = true) -> trimmed.substring(11)
            !hasScheme && trimmed.matches(Regex("""^[A-Za-z0-9-]+/[A-Za-z0-9._-]+$""")) -> trimmed
            else -> return null
        }
        val parts = cleaned.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val owner = parts[0].trim()
        val repo = parts[1].removeSuffix(".git").trim()
        if (!owner.matches(Regex("""^[A-Za-z0-9-]+$""")) || !repo.matches(Regex("""^[A-Za-z0-9._-]+$"""))) {
            return null
        }
        return owner to repo
    }

    suspend fun fetchRepoMeta(rawUrl: String): Result<GitHubRepoMeta> = withContext(Dispatchers.IO) {
        runCatching {
            val (owner, repo) = parseRepoUrl(rawUrl)
                ?: throw IllegalArgumentException("Enter a valid GitHub URL like https://github.com/owner/repo")

            val repoReq = Request.Builder()
                .url("https://api.github.com/repos/$owner/$repo")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "AppBuild-Android/1.0")
                .build()

            val body = httpClient.newCall(repoReq).execute().use { resp ->
                if (resp.code == 404) throw IllegalStateException("Repository not found or is private.")
                if (resp.code == 403) throw IllegalStateException("GitHub API rate limit reached. Try again later.")
                if (!resp.isSuccessful) throw IllegalStateException("GitHub returned HTTP ${resp.code}.")
                resp.body?.string() ?: throw IllegalStateException("Empty response from GitHub.")
            }
            val json = JSONObject(body)
            val defaultBranch = json.optString("default_branch", "main")
            val desc = json.optString("description", "").takeUnless { it == "null" }.orEmpty()
            val lang = json.optString("language", "Mixed").takeUnless { it == "null" }.orEmpty()
            val stars = json.optInt("stargazers_count", 0)

            val branches = mutableListOf<String>()
            runCatching {
                val brReq = Request.Builder()
                    .url("https://api.github.com/repos/$owner/$repo/branches?per_page=15")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "AppBuild-Android/1.0")
                    .build()
                httpClient.newCall(brReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val arr = JSONArray(resp.body?.string() ?: "[]")
                        for (i in 0 until arr.length()) {
                            branches += arr.getJSONObject(i).getString("name")
                        }
                    }
                }
            }
            if (branches.isEmpty()) branches += defaultBranch

            GitHubRepoMeta(owner, repo, desc, defaultBranch, lang.ifBlank { "Mixed" }, branches, stars)
        }
    }

    suspend fun downloadAndExtractRepo(
        rawUrl: String,
        branchOverride: String? = null
    ): Result<GitHubImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val meta = fetchRepoMeta(rawUrl).getOrThrow()
            val branch = branchOverride?.takeIf { it.isNotBlank() } ?: meta.defaultBranch
            if (!branch.matches(Regex("""^[A-Za-z0-9._/\-]+$"""))) {
                throw IllegalArgumentException("Invalid branch name.")
            }
            val zipUrl = "https://codeload.github.com/${meta.owner}/${meta.repo}/zip/refs/heads/$branch"
            val req = Request.Builder()
                .url(zipUrl)
                .header("User-Agent", "AppBuild-Android/1.0")
                .build()

            val report = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Failed to download branch '$branch' (HTTP ${resp.code}).")
                val stream = resp.body?.byteStream()
                    ?: throw IllegalStateException("Empty archive stream from GitHub.")
                ArchiveManager.extractZip(stream, stripSingleRootFolder = true)
            }
            if (report.files.isEmpty()) {
                throw IllegalStateException("No supported text/source files were extracted from this repository.")
            }
            GitHubImportResult(meta, branch, report)
        }
    }
}
