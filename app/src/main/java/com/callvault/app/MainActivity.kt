package com.callvault.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import android.os.Build
import android.os.Bundle
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF101114)
private val Panel = Color(0xFF1A1C21)
private val Gold = Color(0xFFD6B56D)
private val Muted = Color(0xFF9A9CA5)

class MainActivity : AppCompatActivity() {
    private var telephonyManager: TelephonyManager? = null
    private var callStateListener: PhoneStateListener? = null
    private val callState = mutableIntStateOf(TelephonyManager.CALL_STATE_IDLE)
    private val recording = mutableStateOf(false)
    private val archiveRevision = mutableIntStateOf(0)
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }
    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> importSelectedRecordings(uris) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNeededPermissions()
        val prefs = getSharedPreferences("callvault_preferences", Context.MODE_PRIVATE)
        val savedLanguage = prefs.getString("language", "tr") ?: "tr"
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(savedLanguage))
        setContent {
            var language by remember { mutableStateOf(savedLanguage) }
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Gold, secondary = Gold, background = Ink, surface = Panel,
                onPrimary = Ink, onBackground = Color.White, onSurface = Color.White
            )) {
                CallVaultScreen(
                    callState = callState.intValue,
                    isRecording = recording.value,
                    archiveRevision = archiveRevision.intValue,
                    language = language,
                    recordings = ::recordingFiles,
                    onStart = ::startRecording,
                    onStop = ::stopRecording,
                    onCheckRoot = ::checkRootStatus,
                    onImport = { importLauncher.launch(arrayOf("audio/*")) },
                    onLanguageChange = { selected ->
                        language = selected
                        prefs.edit().putString("language", selected).apply()
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(selected))
                    }
                )
            }
        }
    }

    private fun requestNeededPermissions() {
        val permissions = mutableListOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) permissions += Manifest.permission.POST_NOTIFICATIONS
        permissionLauncher.launch(permissions.toTypedArray())
    }

    override fun onResume() {
        super.onResume()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
            telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            callStateListener = object : PhoneStateListener() {
                @Deprecated("Deprecated by Android; retained for OEM compatibility")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    callState.intValue = state
                }
            }
            @Suppress("DEPRECATION")
            telephonyManager?.listen(callStateListener, PhoneStateListener.LISTEN_CALL_STATE)
        }
    }

    override fun onPause() {
        @Suppress("DEPRECATION")
        telephonyManager?.listen(callStateListener, PhoneStateListener.LISTEN_NONE)
        super.onPause()
    }

    private fun startRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestNeededPermissions()
            return
        }
        try {
            ContextCompat.startForegroundService(
                this,
                Intent(this, RecorderService::class.java).setAction(RecorderService.ACTION_START)
            )
            recording.value = true
        } catch (_: Exception) {
            recording.value = false
        }
    }

    private fun stopRecording() {
        startService(Intent(this, RecorderService::class.java).setAction(RecorderService.ACTION_STOP))
        recording.value = false
    }

    private fun importSelectedRecordings(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val dir = getExternalFilesDir("Recordings") ?: filesDir
        if (!dir.exists()) dir.mkdirs()
        var imported = 0
        uris.forEachIndexed { index, uri ->
            try {
                val suppliedName = contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: "Call_recording_" + (index + 1)
                val safeBase = suppliedName
                    .substringAfterLast('/')
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .take(80)
                val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
                val target = File(dir, stamp + "_" + safeBase)
                contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                    imported++
                }
            } catch (_: Exception) {
                // Skip inaccessible document URIs; never keep a partial import.
            }
        }
        if (imported > 0) archiveRevision.intValue++
        Toast.makeText(
            this,
            if (imported > 0) getString(R.string.import_success, imported)
            else getString(R.string.import_failed),
            Toast.LENGTH_LONG
        ).show()
    }

    private fun recordingFiles(): List<File> {
        val dir = getExternalFilesDir("Recordings") ?: return emptyList()
        return dir.listFiles()?.filter { it.extension == "m4a" }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    private fun checkRootStatus(): Boolean = try {
        val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
        val output = process.inputStream.bufferedReader().readText()
        process.waitFor() == 0 && output.contains("uid=0")
    } catch (_: Exception) {
        false
    }
}

@Composable
private fun CallVaultScreen(
    callState: Int,
    isRecording: Boolean,
    archiveRevision: Int,
    language: String,
    recordings: () -> List<File>,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onCheckRoot: () -> Boolean,
    onImport: () -> Unit,
    onLanguageChange: (String) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var rootStatus by remember { mutableStateOf<Boolean?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val files = remember(refresh, archiveRevision) { recordings() }
    val callText = when (callState) {
        TelephonyManager.CALL_STATE_RINGING -> stringResource(R.string.call_ringing)
        TelephonyManager.CALL_STATE_OFFHOOK -> stringResource(R.string.call_active)
        else -> stringResource(R.string.no_active_call)
    }

    Scaffold(containerColor = Ink, bottomBar = {
        NavigationBar(containerColor = Panel, contentColor = Gold) {
            NavigationBarItem(tab == 0, { tab = 0 }, icon = { Icon(Icons.Default.Call, null) }, label = { Text(stringResource(R.string.home)) })
            NavigationBarItem(tab == 1, { tab = 1; refresh++ }, icon = { Icon(Icons.Default.FolderOpen, null) }, label = { Text(stringResource(R.string.recordings)) })
            NavigationBarItem(tab == 2, { tab = 2 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text(stringResource(R.string.settings)) })
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().background(Ink).padding(padding).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(Gold, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Lock, null, tint = Ink)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("CALLVAULT", color = Color.White, fontWeight = FontWeight.Black, fontSize = 21.sp, letterSpacing = 2.sp)
                    Text(stringResource(R.string.app_subtitle), color = Muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(26.dp))
            when (tab) {
                0 -> {
                    Text(stringResource(R.string.control_center), color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Spacer(Modifier.height(12.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).background(if (callState == TelephonyManager.CALL_STATE_OFFHOOK) Gold else Muted, CircleShape))
                                Spacer(Modifier.width(9.dp))
                                Text(callText, color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(
                                if (isRecording) stringResource(R.string.recording_active) else stringResource(R.string.recording_not_started),
                                color = if (isRecording) Gold else Muted, fontSize = 14.sp
                            )
                            Spacer(Modifier.height(18.dp))
                            Button(
                                onClick = { if (isRecording) onStop() else onStart() },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if (isRecording) Color(0xFF7D3434) else Gold),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(if (isRecording) Icons.Default.Stop else Icons.Default.Mic, null, tint = if (isRecording) Color.White else Ink)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (isRecording) stringResource(R.string.stop_recording) else stringResource(R.string.start_recording),
                                    color = if (isRecording) Color.White else Ink, fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(stringResource(R.string.consent_note), color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(18.dp)) {
                            Text(stringResource(R.string.audio_limit_title), color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.audio_limit_body), color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(stringResource(R.string.recent_recordings), color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Spacer(Modifier.height(8.dp))
                    if (files.isEmpty()) Text(stringResource(R.string.no_recordings), color = Muted, fontSize = 13.sp)
                    else files.take(3).forEach { RecordingRow(it) }
                }
                1 -> {
                    Text(stringResource(R.string.recording_archive), color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onImport,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, tint = Ink)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.import_call_recordings), color = Ink, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.import_help), color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(12.dp))
                    if (files.isEmpty()) Text(stringResource(R.string.archive_empty), color = Muted)
                    else LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) { items(files) { RecordingRow(it) } }
                }
                else -> {
                    Text(stringResource(R.string.settings), color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Spacer(Modifier.height(12.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(18.dp)) {
                            Text(stringResource(R.string.device_compatibility), color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(7.dp))
                            Text(stringResource(R.string.device_target), color = Muted, fontSize = 12.sp)
                            Spacer(Modifier.height(18.dp))
                            OutlinedButton(onClick = { rootStatus = onCheckRoot() }, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.root_check))
                            }
                            Text(
                                when (rootStatus) {
                                    null -> stringResource(R.string.root_not_checked)
                                    true -> stringResource(R.string.root_granted)
                                    false -> stringResource(R.string.root_denied)
                                }, color = Gold, fontSize = 12.sp
                            )
                            Spacer(Modifier.height(18.dp))
                            Text(stringResource(R.string.language), color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilterChip(language == "tr", { onLanguageChange("tr") }, label = { Text(stringResource(R.string.turkish)) })
                                FilterChip(language == "en", { onLanguageChange("en") }, label = { Text(stringResource(R.string.english)) })
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(stringResource(R.string.privacy_title), color = Color.White, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.privacy_body), color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                            Spacer(Modifier.height(18.dp))
                            Text(stringResource(R.string.developed_by), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun RecordingRow(file: File) {
    val locale = Locale.getDefault()
    val date = remember(file.lastModified(), locale) {
        SimpleDateFormat("dd.MM.yyyy • HH:mm", locale).format(Date(file.lastModified()))
    }
    var playing by remember(file.absolutePath) { mutableStateOf(false) }
    var player by remember(file.absolutePath) { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(file.absolutePath) {
        onDispose { try { player?.release() } catch (_: Exception) { }; player = null }
    }
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).background(Color(0xFF29251C), RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Mic, null, tint = Gold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(file.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("$date  •  ${file.length() / 1024} KB", color = Muted, fontSize = 10.sp)
            }
            IconButton(onClick = {
                if (playing) {
                    try { player?.stop(); player?.release() } catch (_: Exception) { }
                    player = null
                    playing = false
                } else {
                    try {
                        val mp = MediaPlayer()
                        mp.setDataSource(file.absolutePath)
                        mp.setOnCompletionListener { it.release(); player = null; playing = false }
                        mp.prepare()
                        mp.start()
                        player = mp
                        playing = true
                    } catch (_: Exception) { playing = false }
                }
            }) {
                Icon(
                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playing) stringResource(R.string.pause) else stringResource(R.string.play),
                    tint = Gold
                )
            }
        }
    }
}
