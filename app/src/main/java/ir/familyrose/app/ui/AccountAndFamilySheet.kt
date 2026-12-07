package ir.familyrose.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.data.local.UserSession
import ir.familyrose.app.data.remote.RemoteFamilyDto
import ir.familyrose.app.data.remote.RemoteMemberDto
import ir.familyrose.app.data.sync.SyncRepository
import kotlinx.coroutines.launch

@Composable
fun AccountAndFamilyDialog(
    session: UserSession,
    repo: SyncRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalRosePalette.current

    var authMode by remember { mutableStateOf("login") } // login | signup
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    var familyNameInput by remember { mutableStateOf("") }
    var inviteCodeInput by remember { mutableStateOf("") }
    var joinDisplayName by remember { mutableStateOf(session.displayName ?: "") }

    var familyDto by remember { mutableStateOf<RemoteFamilyDto?>(null) }
    var members by remember { mutableStateOf<List<RemoteMemberDto>>(emptyList()) }

    var editName by remember(session.displayName) { mutableStateOf(session.displayName ?: "") }
    var editGender by remember(session.gender) { mutableStateOf(session.gender) }
    var editBirthDate by remember(session.birthDate) { mutableStateOf(session.birthDate ?: "") }
    var editAccent by remember(session.accentHex) { mutableStateOf(session.accentHex) }

    var newMemberEmail by remember { mutableStateOf("") }
    var newMemberName by remember { mutableStateOf("") }
    var newMemberType by remember { mutableStateOf("member") }

    LaunchedEffect(session.hasFamily) {
        if (session.hasFamily) {
            repo.loadFamilyInfo().onSuccess { (f, m) ->
                familyDto = f
                members = m
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (palette.isDark) Color(0xFF141824) else Color(0xFFF9FAFD),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.FamilyRestroom, contentDescription = null, tint = palette.accent)
                Text("حساب کاربری و خانواده", fontWeight = FontWeight.ExtraBold, color = palette.text, fontSize = 16.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!session.isLoggedIn) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.soft)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("login" to "ورود", "signup" to "ثبت‌نام جدید").forEach { (id, lbl) ->
                            val active = authMode == id
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (active) palette.accent else Color.Transparent)
                                    .clickable { authMode = id; statusMsg = null }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) Color(0xFF111318) else palette.text)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("ایمیل") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("رمز عبور") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    statusMsg?.let { Text(it, fontSize = 11.sp, color = palette.amber) }

                    Button(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                val res = if (authMode == "login") repo.signIn(email, password) else repo.signUp(email, password)
                                statusMsg = res.fold(
                                    onSuccess = {
                                        if (repo.sessionPrefs.current().hasFamily) "ورود و همگام‌سازی کامل شد"
                                        else "وارد شدید! حالا خانواده بسازید یا با کد دعوت عضو شوید"
                                    },
                                    onFailure = { "خطا: ${it.message}" }
                                )
                                busy = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (busy) "در حال اتصال..." else if (authMode == "login") "ورود به حساب" else "ساخت حساب و ورود",
                            color = Color(0xFF111318),
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (!session.hasFamily) {
                    Text(
                        "وارد شده با ${session.email ?: "حساب کاربری"}",
                        fontSize = 12.sp,
                        color = palette.green,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = joinDisplayName,
                        onValueChange = { joinDisplayName = it },
                        label = { Text("نام نمایشی شما در خانواده") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    GlisseCard(paddingDp = 12.dp) {
                        Text("ساخت خانوادهٔ جدید", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = familyNameInput,
                            onValueChange = { familyNameInput = it },
                            label = { Text("نام خانواده (مثلاً خانوادهٔ ما)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            enabled = !busy && familyNameInput.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    busy = true
                                    statusMsg = repo.createFamily(familyNameInput, joinDisplayName).fold(
                                        onSuccess = { "خانواده ساخته شد و متصل شدید!" },
                                        onFailure = { "خطا: ${it.message}" }
                                    )
                                    busy = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("ساخت خانواده", color = Color(0xFF111318), fontWeight = FontWeight.Bold) }
                    }

                    GlisseCard(paddingDp = 12.dp) {
                        Text("پیوستن با کد دعوت", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = inviteCodeInput,
                            onValueChange = { inviteCodeInput = it.uppercase() },
                            label = { Text("کد دعوت خانواده") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            enabled = !busy && inviteCodeInput.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    busy = true
                                    statusMsg = repo.joinFamily(inviteCodeInput, joinDisplayName).fold(
                                        onSuccess = { "به خانواده پیوستید!" },
                                        onFailure = { "کد دعوت نامعتبر یا خطا: ${it.message}" }
                                    )
                                    busy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("عضویت در خانواده", color = palette.accent, fontWeight = FontWeight.Bold) }
                    }

                    statusMsg?.let { Text(it, fontSize = 11.sp, color = palette.amber) }
                    TextButton(onClick = { scope.launch { repo.signOut() } }) {
                        Text("خروج از حساب", color = palette.red)
                    }
                } else {
                    // Connected Family View
                    GlisseCard(paddingDp = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(familyDto?.name ?: "خانوادهٔ متصل", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = palette.accent)
                                Text(session.email ?: "", fontSize = 11.sp, color = palette.muted)
                            }
                            familyDto?.inviteCode?.takeIf { it.isNotBlank() }?.let { code ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.accent.copy(alpha = 0.18f))
                                        .clickable {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("invite_code", code))
                                            statusMsg = "کد دعوت $code کپی شد"
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = palette.accent, modifier = Modifier.size(14.dp))
                                    Text(code, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                                }
                            }
                        }
                    }

                    // Edit My Profile
                    GlisseCard(paddingDp = 12.dp) {
                        Text("ویرایش پروفایل من", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it },
                            label = { Text("نام نمایشی") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("male" to "آقا", "female" to "خانم (نمایش گزینه معذورم)").forEach { (g, lbl) ->
                                FilterChip(
                                    selected = editGender == g,
                                    onClick = { editGender = g },
                                    label = { Text(lbl, fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        OutlinedTextField(
                            value = editBirthDate,
                            onValueChange = { editBirthDate = it },
                            label = { Text("تاریخ تولد میلادی (اختیاری: YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EventColorSwatches.take(7).forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColor(hex))
                                        .border(
                                            width = if (editAccent.equals(hex, true)) 2.5.dp else 0.dp,
                                            color = if (editAccent.equals(hex, true)) Color.White else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable { editAccent = hex }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            enabled = !busy,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    statusMsg = repo.updateProfile(editName.ifBlank { "عضو" }, editGender, editBirthDate.ifBlank { null }, editAccent).fold(
                                        onSuccess = { "پروفایل ذخیره و همگام شد" },
                                        onFailure = { "خطا: ${it.message}" }
                                    )
                                    repo.loadFamilyInfo().onSuccess { (f, m) -> familyDto = f; members = m }
                                    busy = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("ذخیره پروفایل", color = Color(0xFF111318), fontWeight = FontWeight.Bold) }
                    }

                    // Family Members List
                    if (members.isNotEmpty()) {
                        GlisseCard(paddingDp = 12.dp) {
                            Text("اعضای خانواده (${members.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                            Spacer(Modifier.height(6.dp))
                            members.forEach { m ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColor(m.accentColor ?: "#D88C9A"))
                                        )
                                        Column {
                                            Text(m.displayName ?: "عضو", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
                                            Text(m.email ?: if (m.gender == "female") "خانم" else "آقا", fontSize = 10.sp, color = palette.muted)
                                        }
                                    }
                                    Text(
                                        when (m.role) {
                                            "owner" -> "سرپرست"
                                            "partner" -> "همراه"
                                            else -> "عضو"
                                        },
                                        fontSize = 10.sp,
                                        color = palette.accent
                                    )
                                }
                            }
                        }
                    }

                    // Invite / Add Member by Email
                    GlisseCard(paddingDp = 12.dp) {
                        Text("افزودن عضو با ایمیل", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = newMemberEmail,
                            onValueChange = { newMemberEmail = it },
                            label = { Text("ایمیل عضو") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedTextField(
                            value = newMemberName,
                            onValueChange = { newMemberName = it },
                            label = { Text("نام عضو") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("member" to "عضو", "mother" to "مادر/همسر", "child" to "فرزند").forEach { (t, lbl) ->
                                FilterChip(
                                    selected = newMemberType == t,
                                    onClick = { newMemberType = t },
                                    label = { Text(lbl, fontSize = 10.sp) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            enabled = !busy && newMemberEmail.isNotBlank() && newMemberName.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    busy = true
                                    statusMsg = repo.addFamilyMember(newMemberEmail, newMemberName, newMemberType).fold(
                                        onSuccess = {
                                            newMemberEmail = ""; newMemberName = ""
                                            repo.loadFamilyInfo().onSuccess { (f, m) -> familyDto = f; members = m }
                                            "عضو جدید اضافه شد"
                                        },
                                        onFailure = { "خطا: ${it.message}" }
                                    )
                                    busy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("افزودن به خانواده", color = palette.accent) }
                    }

                    statusMsg?.let { Text(it, fontSize = 11.sp, color = palette.amber) }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                repo.signOut()
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("خروج از حساب کاربری", color = palette.red) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن", color = palette.accent, fontWeight = FontWeight.Bold) }
        }
    )
}
