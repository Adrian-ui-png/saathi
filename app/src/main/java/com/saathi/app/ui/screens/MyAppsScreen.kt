package com.saathi.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.saathi.app.launcher.InstalledAppInfo
import com.saathi.app.ui.components.SaathiBackTopBar
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.components.SectionHeader
import com.saathi.app.ui.theme.BorderSoft
import com.saathi.app.ui.theme.CardWhite
import com.saathi.app.ui.theme.CreamBackground
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.LightBlue
import com.saathi.app.ui.theme.LightBlueAccent
import com.saathi.app.ui.theme.SaathiTheme
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.SoftMintAccent
import com.saathi.app.ui.theme.TextMuted
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary

@Composable
fun MyAppsScreen(
    installedApps: List<InstalledAppInfo>,
    pinnedPackageNames: Set<String>,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredApps = remember(installedApps, searchQuery) {
        if (searchQuery.isBlank()) {
            installedApps
        } else {
            val q = searchQuery.trim().lowercase()
            installedApps.filter { it.label.lowercase().contains(q) }
        }
    }

    val pinnedApps = remember(filteredApps, pinnedPackageNames) {
        filteredApps.filter { it.packageName in pinnedPackageNames }
    }

    val otherApps = remember(filteredApps, pinnedPackageNames) {
        filteredApps.filterNot { it.packageName in pinnedPackageNames }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreamBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SaathiBackTopBar(
            title = "My Apps",
            onBackClick = onBackClick,
            trailingContent = {
                OutlinedButton(
                    onClick = onOpenSystemSettings,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Phone Settings",
                        tint = DeepTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Phone Settings",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = DeepTeal,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            placeholder = {
                Text(
                    text = "Search any app on this phone...",
                    style = MaterialTheme.typography.bodyLarge.copy(color = TextMuted)
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = DeepTeal
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = DeepTeal,
                unfocusedBorderColor = BorderSoft,
                focusedContainerColor = CardWhite,
                unfocusedContainerColor = CardWhite
            )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (pinnedApps.isNotEmpty()) {
                item {
                    SectionHeader(title = "Pinned Apps")
                }

                items(pinnedApps.chunked(2), key = { row -> row.joinToString { it.packageName } }) { rowApps ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowApps.forEach { app ->
                            PinnedAppCard(
                                app = app,
                                onLaunch = { onLaunchApp(app) },
                                onUnpin = { onTogglePin(app.packageName) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowApps.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader(
                    title = if (pinnedApps.isNotEmpty()) "All Phone Apps (${otherApps.size})" else "All Phone Apps (${filteredApps.size})"
                )
            }

            if (filteredApps.isEmpty()) {
                item {
                    SaathiSurfaceCard(
                        contentPadding = PaddingValues(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = null,
                                tint = DeepTeal,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No matching apps found",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Try clearing the search box above.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                            )
                        }
                    }
                }
            } else {
                val listToShow = if (pinnedApps.isNotEmpty()) otherApps else filteredApps
                items(listToShow, key = { it.packageName }) { app ->
                    AppListRowCard(
                        app = app,
                        isPinned = app.packageName in pinnedPackageNames,
                        onLaunch = { onLaunchApp(app) },
                        onTogglePin = { onTogglePin(app.packageName) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun PinnedAppCard(
    app: InstalledAppInfo,
    onLaunch: () -> Unit,
    onUnpin: () -> Unit,
    modifier: Modifier = Modifier
) {
    SaathiSurfaceCard(
        onClick = onLaunch,
        containerColor = CardWhite,
        borderColor = SoftMintAccent.copy(alpha = 0.3f),
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            AppIconBadge(app = app, size = 54.dp)
            IconButton(
                onClick = onUnpin,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = "Unpin ${app.label}",
                    tint = DeepTeal,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = app.label,
            style = MaterialTheme.typography.titleMedium.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "Tap to open",
            style = MaterialTheme.typography.bodySmall.copy(color = SoftMintAccent)
        )
    }
}

@Composable
private fun AppListRowCard(
    app: InstalledAppInfo,
    isPinned: Boolean,
    onLaunch: () -> Unit,
    onTogglePin: () -> Unit
) {
    SaathiSurfaceCard(
        onClick = onLaunch,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                AppIconBadge(app = app, size = 48.dp)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Tap to open",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                }
            }

            IconButton(
                onClick = onTogglePin,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isPinned) DeepTealContainer else LightBlue.copy(alpha = 0.55f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = if (isPinned) "Unpin ${app.label}" else "Pin ${app.label}",
                    tint = if (isPinned) DeepTeal else LightBlueAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AppIconBadge(
    app: InstalledAppInfo,
    size: androidx.compose.ui.unit.Dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(SoftMint),
        contentAlignment = Alignment.Center
    ) {
        if (app.iconBitmap != null) {
            Image(
                bitmap = app.iconBitmap,
                contentDescription = app.label,
                modifier = Modifier
                    .size(size * 0.78f)
                    .clip(RoundedCornerShape(10.dp))
            )
        } else {
            Text(
                text = app.label.take(1).uppercase(),
                style = MaterialTheme.typography.titleLarge.copy(
                    color = DeepTeal,
                    fontWeight = FontWeight.ExtraBold
                )
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MyAppsScreenPreview() {
    SaathiTheme {
        MyAppsScreen(
            installedApps = listOf(
                InstalledAppInfo("com.android.dialer", "Phone", isPinnedDefault = true),
                InstalledAppInfo("com.whatsapp", "WhatsApp", isPinnedDefault = true),
                InstalledAppInfo("com.android.camera", "Camera", isPinnedDefault = false),
                InstalledAppInfo("com.google.android.youtube", "YouTube", isPinnedDefault = false)
            ),
            pinnedPackageNames = setOf("com.android.dialer", "com.whatsapp"),
            onLaunchApp = {},
            onTogglePin = {},
            onOpenSystemSettings = {},
            onBackClick = {}
        )
    }
}
