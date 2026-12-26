package ir.familyrose.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.data.local.DisciplineLogEntity
import ir.familyrose.app.data.local.DisciplineRowEntity
import ir.familyrose.app.util.PersianDateUtil

@Composable
fun DisciplineMatrixSlide(
    rows: List<DisciplineRowEntity>,
    logs: List<DisciplineLogEntity>,
    period: Int,
    onChangePeriod: (Int) -> Unit,
    onAddRow: (String) -> Unit,
    onDeleteRow: (String) -> Unit,
    onToggleCell: (rowId: String, dayIndex: Int) -> Unit
) {
    var newRowTitle by remember { mutableStateOf("") }
    var showEmergencyCalm by remember { mutableStateOf(false) }
    val horizontalScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()

    val startOffset = period * 40
    val dayIndices = remember(period) { (0 until 40).map { startOffset + it } }
    val checkedSet = remember(logs) { logs.map { it.rowId to it.dayIndex }.toSet() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + Period Pager (opens a new 40-day sheet every 40 days)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(AppColors.Card)
                .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "جدول ۴۰ روزه نظم و ترک عادت",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.Text
                    )
                    Text(
                        "برگه ${PersianDateUtil.toFaDigits(period + 1)} (روز ${PersianDateUtil.toFaDigits(startOffset + 1)} تا ${PersianDateUtil.toFaDigits(startOffset + 40)})",
                        fontSize = 11.sp,
                        color = AppColors.Rose
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { showEmergencyCalm = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("آرامش فوری", fontSize = 10.sp, color = Color(0xFF34D399))
                    }
                    OutlinedButton(
                        enabled = period > 0,
                        onClick = { onChangePeriod(period - 1) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("۴۰ روز قبل", fontSize = 11.sp)
                    }
                    Button(
                        onClick = { onChangePeriod(period + 1) },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Rose),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("برگه بعدی", fontSize = 11.sp, color = AppColors.Bg, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newRowTitle,
                    onValueChange = { newRowTitle = it },
                    placeholder = { Text("ردیف جدید (عبادت، باشگاه یا پرهیز از عادت...)", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = newRowTitle.isNotBlank(),
                    onClick = {
                        onAddRow(newRowTitle)
                        newRowTitle = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Rose)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "افزودن", tint = AppColors.Bg)
                }
            }
        }

        // Scrollable 40-day grid with fixed right-side titles
        if (rows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppColors.Card)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "هنوز ردیفی ثبت نشده؛ از کادر بالا اولین کار روزمره یا ترک عادت خود را اضافه کنید.",
                    fontSize = 13.sp,
                    color = AppColors.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppColors.Card)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
                    .padding(10.dp)
                    .verticalScroll(verticalScroll)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    // Fixed Title Column (sticky on right in RTL)
                    Column(modifier = Modifier.width(136.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppColors.Soft),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("عمل / برنامه", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AppColors.Muted)
                        }
                        rows.forEach { row ->
                            val rowCheckedCount = dayIndices.count { (row.id to it) in checkedSet }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .padding(vertical = 2.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AppColors.Soft)
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        row.title,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AppColors.Text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${PersianDateUtil.toFaDigits(rowCheckedCount)}/۴۰",
                                        fontSize = 9.sp,
                                        color = AppColors.Rose
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteRow(row.id) },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "حذف", tint = AppColors.Muted, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(6.dp))

                    // Horizontally Scrollable 40 Day Columns
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScroll)
                    ) {
                        Row {
                            dayIndices.forEach { dayIdx ->
                                Box(
                                    modifier = Modifier
                                        .size(width = 36.dp, height = 36.dp)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AppColors.Soft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        PersianDateUtil.toFaDigits(dayIdx + 1),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppColors.Muted
                                    )
                                }
                            }
                        }
                        rows.forEach { row ->
                            Row {
                                dayIndices.forEach { dayIdx ->
                                    val checked = (row.id to dayIdx) in checkedSet
                                    Box(
                                        modifier = Modifier
                                            .size(width = 36.dp, height = 44.dp)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (checked) AppColors.Green.copy(alpha = 0.25f) else AppColors.Soft)
                                            .border(
                                                width = 1.dp,
                                                color = if (checked) AppColors.Green else AppColors.Border,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable { onToggleCell(row.id, dayIdx) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (checked) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = AppColors.Green,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmergencyCalm) {
        EmergencyCalmDialog(onDismiss = { showEmergencyCalm = false })
    }
}
