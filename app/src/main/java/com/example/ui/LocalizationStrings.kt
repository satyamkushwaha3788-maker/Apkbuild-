package com.example.ui

data class UiStrings(
    val home: String,
    val builder: String,
    val projects: String,
    val builds: String,
    val heroSubtitle: String,
    val startBuilding: String,
    val quickActions: String,
    val recentProjects: String,
    val guestBadge: String,
    val totalProjects: String,
    val completedBuilds: String,
    val failedBuilds: String,
    val activeJobs: String,
    val storageUsed: String,
    val promptHint: String,
    val generateBtn: String,
    val modifyBtn: String
)

fun localizedStrings(lang: String): UiStrings = when (lang) {
    "HI" -> UiStrings(
        home = "होम",
        builder = "बिल्डर",
        projects = "प्रोजेक्ट्स",
        builds = "बिल्ड्स",
        heroSubtitle = "अपना आइडिया लिखें। कोड, प्रीव्यू और एक्सपोर्ट तुरंत पाएं।",
        startBuilding = "AI से बनाएं",
        quickActions = "त्वरित टूल",
        recentProjects = "हाल के प्रोजेक्ट्स",
        guestBadge = "लोकल गेस्ट मोड • लॉगिन ज़रूरी नहीं",
        totalProjects = "प्रोजेक्ट्स",
        completedBuilds = "सफल",
        failedBuilds = "फेल",
        activeJobs = "एक्टिव",
        storageUsed = "स्टोरेज",
        promptHint = "अपना ऐप या वेबसाइट हिंदी, हिंग्लिश या इंग्लिश में बताएं...",
        generateBtn = "प्रोजेक्ट बनाएं",
        modifyBtn = "प्रोजेक्ट अपडेट करें"
    )
    "HINGLISH" -> UiStrings(
        home = "Home",
        builder = "Builder",
        projects = "Projects",
        builds = "Builds",
        heroSubtitle = "Apna idea likho — real code, live preview aur build export turant.",
        startBuilding = "AI Se Banao",
        quickActions = "Quick Tools",
        recentProjects = "Recent Projects",
        guestBadge = "Local Guest Mode • No Login",
        totalProjects = "Projects",
        completedBuilds = "Built",
        failedBuilds = "Failed",
        activeJobs = "Active",
        storageUsed = "Storage",
        promptHint = "Apna app ya website Hinglish, Hindi ya English mein describe karo...",
        generateBtn = "Project Generate Karo",
        modifyBtn = "Changes Apply Karo"
    )
    else -> UiStrings(
        home = "Home",
        builder = "Builder",
        projects = "Projects",
        builds = "Builds",
        heroSubtitle = "Your Idea. Your Code. Your App.",
        startBuilding = "Build with AI",
        quickActions = "Quick Actions",
        recentProjects = "Recent Projects",
        guestBadge = "Local Guest Mode • No Login",
        totalProjects = "Projects",
        completedBuilds = "Completed",
        failedBuilds = "Failed",
        activeJobs = "Active",
        storageUsed = "Storage",
        promptHint = "Describe your app or website in English, Hindi, or Hinglish...",
        generateBtn = "Generate Project",
        modifyBtn = "Modify Project"
    )
}
