package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Games
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.ProjectTemplateType
import com.example.data.templates.ProjectTemplates
import com.example.data.templates.StarterTemplate
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioGlassCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonViolet

@Composable
fun TemplatesScreen(
    language: AppLanguage,
    onCloneTemplate: (StarterTemplate) -> Unit,
) {
    val isBn = language == AppLanguage.BENGALI
    val categories = remember { listOf("All") + ProjectTemplates.all.map { it.category }.distinct() }
    var selectedCategory by remember { mutableStateOf("All") }

    val filtered = remember(selectedCategory) {
        if (selectedCategory == "All") ProjectTemplates.all
        else ProjectTemplates.all.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item("header") {
            Column {
                Text(
                    text = if (isBn) "স্টার্টার টেমপ্লেটস" else "Starter Templates",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isBn) "এক ক্লিকে প্রজেক্ট তৈরি করে এডিট ও লাইভ প্রিভিউ করুন"
                    else "Clone a complete HTML/CSS/JS starter project and run it instantly in Live Preview.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                        )
                    }
                }
            }
        }

        items(filtered, key = { it.id }) { template ->
            val icon = when (template.type) {
                ProjectTemplateType.LANDING -> Icons.Default.Web
                ProjectTemplateType.PORTFOLIO -> Icons.Default.Person
                ProjectTemplateType.CALCULATOR -> Icons.Default.Calculate
                ProjectTemplateType.TODO -> Icons.Default.CheckCircle
                ProjectTemplateType.DASHBOARD -> Icons.Default.Analytics
                ProjectTemplateType.GAME -> Icons.Default.Games
                else -> Icons.Default.Code
            }

            StudioGlassCard(borderColor = NeonViolet.copy(alpha = 0.35f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(icon, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(30.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(template.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${template.files.size} files • ${template.category}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                        )
                    }
                    StatusPill(template.entryFile, NeonViolet)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = template.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                GradientActionButton(
                    text = if (isBn) "ক্লোন করে ওপেন করুন" else "Use Template",
                    icon = Icons.Default.RocketLaunch,
                    onClick = { onCloneTemplate(template) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "clone_${template.id}",
                )
            }
        }
    }
}
