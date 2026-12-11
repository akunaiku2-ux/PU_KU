package com.example.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ErrorStateCard
import com.example.core.designsystem.ExpressiveLoadingBlock
import com.example.core.designsystem.ExpressiveSheet
import com.example.core.designsystem.OrionCtaButton
import com.example.core.designsystem.OrionPolygonIcon
import com.example.core.designsystem.SectionTitle
import com.example.core.designsystem.SegmentedGroup
import com.example.core.designsystem.SegmentedRow
import com.example.core.designsystem.SheetTitle
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.Sym
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.TonalCircleIcon
import com.example.core.designsystem.readableWidth
import com.example.core.designsystem.reveal
import com.example.core.designsystem.toTop
import com.example.core.designsystem.tnum
import com.example.data.auth.AuthState
import com.example.data.local.UserSettings
import com.example.domain.model.DivisionNode
import com.example.domain.model.formatBytes
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AccountAndSettingsScreen(
    authState: AuthState,
    accountState: AccountUiState,
    settings: UserSettings,
    scrollToTopTrigger: Int = 0,
    bottomPadding: Dp = 24.dp,
    onOpenLogin: () -> Unit,
    onLogout: () -> Unit,
    onRefreshDashboard: () -> Unit,
    onOpenItem: (Int) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onReduceMotionChange: (Boolean) -> Unit,
    onSelectProgram: (DivisionNode?) -> Unit,
    onCacheLimitChange: (Int) -> Unit,
    onClearTempCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showProgramPicker by remember { mutableStateOf(false) }
    var sliderMb by remember(settings.maxPdfCacheMb) {
        mutableFloatStateOf(settings.maxPdfCacheMb.toFloat())
    }
    val listState = rememberLazyListState()

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) listState.toTop()
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier.readableWidth().reveal(0),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OrionPolygonIcon(
                    icon = Sym.PersonFilled,
                    polygon = MaterialShapes.Cookie6Sided,
                    size = 42.dp
                )
                Column {
                    Text(
                        text = "Akun & Pengaturan",
                        style = MaterialTheme.typography.headlineSmallEmphasized
                    )
                    Text(
                        text = "Akses anggota, tema tonal, & manajemen cache PDF",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Auth Card (Guest vs Authenticated Profile)
        item {
            Column(modifier = Modifier.readableWidth().reveal(1)) {
                when (authState) {
                    is AuthState.Guest -> {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OrionPolygonIcon(
                                        icon = Sym.Person,
                                        polygon = MaterialShapes.Cookie9Sided,
                                        size = 48.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "Mode Tamu",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            StatusPill(
                                                text = "Akses Publik",
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                        Text(
                                            text = "Masuk dengan akun RAMA Unimal untuk mengunduh Full-text.pdf terproteksi dan memantau status unggah mandiri.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OrionCtaButton(
                                        text = "Masuk Akun RAMA",
                                        icon = Sym.Login,
                                        onClick = onOpenLogin,
                                        modifier = Modifier.testTag("open_login_button")
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("https://rama.unimal.ac.id/cgi/register")
                                            )
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Daftar Akun Baru di RAMA")
                                    }
                                }
                            }
                        }
                    }

                    is AuthState.Authenticated -> {
                        val profile = accountState.profile ?: authState.profile
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OrionPolygonIcon(
                                        icon = Sym.VerifiedUser,
                                        polygon = MaterialShapes.Cookie9Sided,
                                        size = 48.dp,
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = profile.fullName.ifBlank { profile.username },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = buildString {
                                                append("@${profile.username}")
                                                if (profile.userType.isNotBlank()) append(" • ${profile.userType}")
                                            },
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (profile.email.isNotBlank() || profile.userIdNumber.isNotBlank()) {
                                            Text(
                                                text = listOf(profile.userIdNumber, profile.email)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall.tnum(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = onRefreshDashboard,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("refresh_dashboard_button")
                                    ) {
                                        Icon(Sym.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Segarkan Status")
                                    }
                                    OutlinedButton(
                                        onClick = onLogout,
                                        modifier = Modifier.testTag("logout_button")
                                    ) {
                                        Icon(Sym.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Keluar")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Read-Only Manage Deposits Section (only when signed in)
        if (authState is AuthState.Authenticated) {
            item {
                Column(
                    modifier = Modifier.readableWidth().reveal(2),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionTitle(
                        title = "Status Unggah Mandiri",
                        subtitle = "Mode baca-saja (Read-Only)",
                        action = {
                            StatusPill(
                                text = "${accountState.deposits.size} item",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    )
                    when {
                        accountState.isLoadingDashboard -> {
                            ExpressiveLoadingBlock("Memuat daftar Manage Deposits…")
                        }
                        accountState.dashboardError != null -> {
                            ErrorStateCard(
                                message = accountState.dashboardError,
                                onRetry = onRefreshDashboard
                            )
                        }
                        accountState.deposits.isEmpty() -> {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Belum ada entri unggahan aktif pada akun Anda.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                        else -> {
                            SegmentedGroup {
                                accountState.deposits.forEachIndexed { idx, dep ->
                                    val pillColors = when {
                                        dep.status.contains("Live", true) ->
                                            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                        dep.status.contains("Review", true) ->
                                            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                                        else ->
                                            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                    SegmentedRow(
                                        index = idx,
                                        count = accountState.deposits.size,
                                        title = dep.title,
                                        subtitle = listOf(dep.itemType, dep.lastModified)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • "),
                                        trailing = {
                                            StatusPill(
                                                text = dep.status,
                                                containerColor = pillColors.first,
                                                contentColor = pillColors.second
                                            )
                                        },
                                        onClick = if (dep.eprintId > 0) {
                                            { onOpenItem(dep.eprintId) }
                                        } else null
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Theme & Material 3 Expressive Preferences
        item {
            Column(
                modifier = Modifier.readableWidth().reveal(3),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionTitle(title = "Tampilan & Gerak")
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TonalCircleIcon(icon = Sym.Palette, tintSeed = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Mode Tema Tonal",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                val hasDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                val settingsRowsCount = if (hasDynamic) 3 else 2
                SegmentedGroup {
                    var idx = 0
                    if (hasDynamic) {
                        SegmentedRow(
                            index = idx++,
                            count = settingsRowsCount,
                            title = "Material You (Dynamic Color)",
                            subtitle = "Serasikan aksen warna dari wallpaper sistem Android",
                            trailing = {
                                Switch(
                                    checked = settings.dynamicColor,
                                    onCheckedChange = onDynamicColorChange,
                                    modifier = Modifier.testTag("dynamic_color_switch")
                                )
                            },
                            onClick = { onDynamicColorChange(!settings.dynamicColor) }
                        )
                    }
                    SegmentedRow(
                        index = idx++,
                        count = settingsRowsCount,
                        title = "Kurangi Animasi (Reduce Motion)",
                        subtitle = "Gunakan transisi instan agar lebih ringan dan hemat daya",
                        trailing = {
                            Switch(
                                checked = settings.reduceMotion,
                                onCheckedChange = onReduceMotionChange,
                                modifier = Modifier.testTag("reduce_motion_switch")
                            )
                        },
                        onClick = { onReduceMotionChange(!settings.reduceMotion) }
                    )
                    SegmentedRow(
                        index = idx,
                        count = settingsRowsCount,
                        title = "Program Studi Default",
                        subtitle = settings.myDepartmentLabel.ifBlank { "Belum dipilih (ketuk untuk atur)" },
                        leading = {
                            TonalCircleIcon(icon = Sym.School, tintSeed = MaterialTheme.colorScheme.secondary)
                        },
                        trailing = { Icon(Sym.ChevronRight, contentDescription = null) },
                        onClick = { showProgramPicker = true },
                        modifier = Modifier.testTag("settings_program_picker_row")
                    )
                }
            }
        }

        // Cache & Storage Manager
        item {
            Column(
                modifier = Modifier.readableWidth().reveal(4),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionTitle(title = "Penyimpanan & Cache PDF")
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Cache Sementara", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = formatBytes(accountState.tempCacheBytes),
                                    style = MaterialTheme.typography.titleMedium.tnum()
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Brankas PDF Offline", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = formatBytes(accountState.offlineVaultBytes),
                                    style = MaterialTheme.typography.titleMedium.tnum(),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Text(
                            text = "Batas Otomatis Cache Sementara: ${sliderMb.roundToInt()} MB",
                            style = MaterialTheme.typography.bodySmall.tnum(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = sliderMb,
                            onValueChange = { sliderMb = it },
                            onValueChangeFinished = { onCacheLimitChange(sliderMb.roundToInt()) },
                            valueRange = 50f..1000f
                        )

                        FilledTonalButton(
                            onClick = onClearTempCache,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clear_temp_cache_button")
                        ) {
                            Icon(Sym.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Bersihkan Cache Sementara")
                        }
                        Text(
                            text = "Bookmark dan berkas di Brankas PDF Offline tidak akan ikut terhapus.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // About RAMA Unimal
        item {
            SegmentedGroup(modifier = Modifier.readableWidth().reveal(5)) {
                SegmentedRow(
                    index = 0,
                    count = 1,
                    title = "RAMA Unimal Mobile (100% Native)",
                    subtitle = "Klien EPrints native tanpa WebView • Universitas Malikussaleh",
                    leading = {
                        TonalCircleIcon(icon = Sym.Info, tintSeed = MaterialTheme.colorScheme.secondary)
                    }
                )
            }
        }
    }

    if (showProgramPicker) {
        ProgramPickerSheet(
            selectedFilter = settings.myDepartmentFilter,
            onSelect = { prog ->
                onSelectProgram(prog)
                showProgramPicker = false
            },
            onDismiss = { showProgramPicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoginBottomSheet(
    isLoggingIn: Boolean,
    errorMessage: String?,
    onLogin: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    ExpressiveSheet(onDismiss = onDismiss, dismissible = !isLoggingIn) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetTitle(
                title = "Masuk Akun RAMA Unimal",
                icon = Sym.Lock,
                subtitle = "Kredensial disimpan terenkripsi di Android Keystore perangkat Anda."
            )

            if (!errorMessage.isNullOrBlank()) {
                ErrorStateCard(message = errorMessage)
            }

            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Username RAMA") },
                singleLine = true,
                enabled = !isLoggingIn,
                leadingIcon = { Icon(Sym.Person, contentDescription = null) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_username_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Kata Sandi") },
                singleLine = true,
                enabled = !isLoggingIn,
                leadingIcon = { Icon(Sym.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = { showPassword = !showPassword },
                        modifier = Modifier.testTag("login_toggle_password")
                    ) {
                        Icon(
                            imageVector = if (showPassword) Sym.VisibilityOff else Sym.Visibility,
                            contentDescription = if (showPassword) "Sembunyikan sandi" else "Tampilkan sandi"
                        )
                    }
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (username.isNotBlank() && password.isNotBlank() && !isLoggingIn) {
                            onLogin(username, password)
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_password_input")
            )

            OrionCtaButton(
                text = if (isLoggingIn) "Memverifikasi Akun…" else "Masuk Sekarang",
                icon = Sym.Login,
                enabled = username.isNotBlank() && password.isNotBlank() && !isLoggingIn,
                loading = isLoggingIn,
                onClick = { onLogin(username, password) },
                modifier = Modifier.testTag("submit_login_button")
            )

            if (!isLoggingIn) {
                TextButton(
                    onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://rama.unimal.ac.id/cgi/register"))
                        )
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Belum punya akun? Daftar di web RAMA Unimal")
                }
            }
        }
    }
}
