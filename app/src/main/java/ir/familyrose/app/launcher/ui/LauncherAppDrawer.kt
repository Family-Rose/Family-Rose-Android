package ir.familyrose.app.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.launcher.model.AppCategoryBucket
import ir.familyrose.app.launcher.model.InstalledAppItem
import ir.familyrose.app.util.PersianDateUtil

@Composable
fun LauncherAppDrawer(
    apps: List<InstalledAppItem>,
    accentColor: Color,
    secondaryColor: Color,
    selfPackage: String,
    onLaunch: (InstalledAppItem) -> Unit,
    onTogglePin: (InstalledAppItem) -> Unit,
    onAppInfo: (InstalledAppItem) -> Unit,
    onUninstall: (InstalledAppItem) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<AppCategoryBucket?>(null) }

    val filtered = remember(apps, query, selectedCategory) {
        val q = query.trim().lowercase()
        apps.filter { app ->
            val catOk = selectedCategory == null || app.category == selectedCategory
            val qOk = q.isEmpty() ||
                app.label.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            catOk && qOk
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0A0E1B).copy(alpha = 0.90f),
                        Color(0xFF070A14).copy(alpha = 0.96f)
                    )
                )
            )
            .systemBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("همه برنامه‌ها", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text(
                    "${PersianDateUtil.toFaDigits(filtered.size)} از ${PersianDateUtil.toFaDigits(apps.size)} برنامه نصب‌شده",
                    fontSize = 11.sp,
                    color = accentColor
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = Color.White)
            }
        }

        // Glass search input
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("جست‌وجوی سریع برنامه (فارسی یا انگلیسی)...", fontSize = 12.sp, color = Color.White.copy(alpha = 0.55f)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = accentColor) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "پاک کردن", tint = Color.White.copy(alpha = 0.7f))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White.copy(alpha = 0.10f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
                focusedBorderColor = accentColor,
                unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = accentColor
            ),
            modifier = Modifier.fillMaxWidth()
        )

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DrawerFilterChip("همه", selectedCategory == null, accentColor) { selectedCategory = null }
            AppCategoryBucket.entries.forEach { bucket ->
                val count = apps.count { it.category == bucket }
                if (count > 0) {
                    DrawerFilterChip(
                        label = "${bucket.labelFa} (${PersianDateUtil.toFaDigits(count)})",
                        selected = selectedCategory == bucket,
                        accent = if (bucket == AppCategoryBucket.PINNED) secondaryColor else accentColor
                    ) { selectedCategory = bucket }
                }
            }
        }

        // Full App Grid inside Drawer (clean & fast for instant lookup)
        if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("برنامه‌ای با این جست‌وجو پیدا نشد.", fontSize = 13.sp, color = Color.White.copy(alpha = 0.65f))
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.componentKey }) { item ->
                    GlassAppTile(
                        item = item,
                        accentColor = accentColor,
                        iconSize = 46.dp,
                        isSelfPackage = item.packageName == selfPackage,
                        onLaunch = {
                            onLaunch(it)
                            onClose()
                        },
                        onTogglePin = onTogglePin,
                        onAppInfo = onAppInfo,
                        onUninstall = onUninstall
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerFilterChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f))
            .border(
                width = 1.dp,
                color = if (selected) accent else Color.White.copy(alpha = 0.20f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.80f)
        )
    }
}
