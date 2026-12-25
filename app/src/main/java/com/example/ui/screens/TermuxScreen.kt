package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectEntity
import com.example.domain.TermuxScriptGenerator
import com.example.ui.AppBuildViewModel
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermuxScreen(
    vm: AppBuildViewModel,
    projects: List<ProjectEntity>,
    initialProjectId: Long?,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudioColors.current
    val ctx = LocalContext.current
    val isTermuxInstalled = remember { TermuxScriptGenerator.isTermuxInstalled(ctx) }

    var selectedType by remember {
        mutableStateOf(
            projects.firstOrNull { it.id == initialProjectId }?.projectType ?: "ANDROID_KOTLIN"
        )
    }
    var selectedName by remember {
        mutableStateOf(
            projects.firstOrNull { it.id == initialProjectId }?.name ?: "MyAndroidApp"
        )
    }
    val workflow = remember(selectedName, selectedType) {
        TermuxScriptGenerator.generate(selectedName, selectedType)
    }

    fun copy(label: String, text: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        vm.notifyToast("$label copied")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Termux Local Build Mode") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(cs.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = extras.success, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Safe Local Compilation Guide", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                    }
                    Text(
                        "App Build never silently executes scripts or claims to control your Termux session. Export your project ZIP, review the commands below, and run them yourself in Termux or Android Studio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        if (isTermuxInstalled) "Termux detected on this device." else "Termux not detected (install from F-Droid/GitHub to run locally).",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isTermuxInstalled) extras.success else extras.warning
                    )
                }
            }

            if (projects.isNotEmpty()) {
                Text("Select Project", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    projects.forEach { proj ->
                        FilterChip(
                            selected = selectedName == proj.name,
                            onClick = {
                                selectedName = proj.name
                                selectedType = proj.projectType
                            },
                            label = { Text(proj.name) }
                        )
                    }
                }
            }

            Text("Build Target", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ANDROID_KOTLIN", "FLUTTER", "REACT_NATIVE", "WEB", "PYTHON", "CPP").forEach { t ->
                    FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t.replace("_", " ")) })
                }
            }

            Surface(
                shape = MaterialTheme.shapes.large,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(workflow.title, style = MaterialTheme.typography.titleSmall, color = cs.primary)
                    Text("Required Packages: ${workflow.requiredPackages.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Text("Expected Output: ${workflow.expectedOutputPath}", style = MaterialTheme.typography.labelSmall, color = extras.success)
                }
            }

            CommandBlock("1. Setup Environment", workflow.setupCommands) { copy("Setup commands", workflow.setupCommands) }
            CommandBlock("2. Extract & Build", workflow.buildCommands) { copy("Build commands", workflow.buildCommands) }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (initialProjectId != null) {
                    Button(
                        onClick = { vm.runBuild(initialProjectId, "TERMUX_SCRIPT") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export ZIP + .sh")
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (!TermuxScriptGenerator.openTermux(ctx)) {
                            vm.notifyToast("Termux app is not installed on this device.")
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Termux")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CommandBlock(title: String, commands: String, onCopy: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudioColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = extras.codeBg,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = cs.onSurface, modifier = Modifier.weight(1f))
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $title", tint = cs.primary, modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = commands,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurface
            )
        }
    }
}
