package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectEntity
import com.example.ui.AppBuildViewModel
import com.example.ui.components.ProjectCard

@Composable
fun ProjectsScreen(
    vm: AppBuildViewModel,
    projects: List<ProjectEntity>,
    onOpenProject: (Long) -> Unit,
    onGoToBuilder: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var menuFor by remember { mutableStateOf<ProjectEntity?>(null) }
    var renameTarget by remember { mutableStateOf<ProjectEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showNewDialog by remember { mutableStateOf(false) }

    val filters = listOf("ALL", "WEB", "ANDROID_KOTLIN", "ANDROID_JAVA", "FLUTTER", "PYTHON", "CPP")
    val filtered = remember(projects, query, filter) {
        projects.filter { p ->
            val matchFilter = filter == "ALL" || p.projectType == filter
            val matchQuery = query.isBlank() ||
                p.name.contains(query, true) ||
                p.primaryLanguage.contains(query, true) ||
                p.description.contains(query, true)
            matchFilter && matchQuery
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(cs.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search projects by name or language...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("projects_search_input")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filters.forEach { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.replace("_", " ")) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (projects.isEmpty()) "No projects yet" else "No matching projects",
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onBackground
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Create a starter template or generate a project with AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { showNewDialog = true }) { Text("New Starter") }
                        TextButton(onClick = onGoToBuilder) { Text("AI Builder") }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { proj ->
                        Box {
                            ProjectCard(
                                project = proj,
                                onClick = { onOpenProject(proj.id) },
                                onMoreClick = { menuFor = proj }
                            )
                            DropdownMenu(
                                expanded = menuFor?.id == proj.id,
                                onDismissRequest = { menuFor = null }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Open Workspace") },
                                    onClick = {
                                        menuFor = null
                                        onOpenProject(proj.id)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Build / Validate") },
                                    onClick = {
                                        menuFor = null
                                        vm.runBuild(proj.id)
                                        vm.notifyToast("Build started for ${proj.name}")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export ZIP") },
                                    onClick = {
                                        menuFor = null
                                        vm.exportProjectZip(proj.id)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Rename") },
                                    onClick = {
                                        renameTarget = proj
                                        renameText = proj.name
                                        menuFor = null
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Duplicate") },
                                    onClick = {
                                        menuFor = null
                                        vm.duplicateProject(proj.id)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete", color = cs.error) },
                                    onClick = {
                                        menuFor = null
                                        vm.deleteProject(proj.id)
                                    }
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }

        FloatingActionButton(
            onClick = { showNewDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("new_project_fab"),
            containerColor = cs.primary,
            contentColor = cs.onPrimary
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "New Project", modifier = Modifier.size(24.dp))
        }
    }

    if (showNewDialog) {
        var name by remember { mutableStateOf("") }
        var template by remember { mutableStateOf("WEB") }
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            title = { Text("New Starter Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Project Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Template", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("WEB", "ANDROID_KOTLIN", "FLUTTER", "PYTHON").forEach { t ->
                            FilterChip(selected = template == t, onClick = { template = t }, label = { Text(t.replace("_", " ")) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.createStarterProject(name.ifBlank { "My $template App" }, template)
                    showNewDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.renameProject(renameTarget!!.id, renameText)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }
}
