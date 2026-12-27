package app.aemu.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.aemu.core.CrashInspector
import app.aemu.core.GuestVm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun CrashInspectorPanel(vm: GuestVm, logLines: List<String>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var report by remember { mutableStateOf<CrashInspector.CrashReport?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            report = withContext(Dispatchers.IO) { CrashInspector.inspect(vm.paths, vm.img, vm.failure, logLines.toList()) }
            delay(2000)
        }
    }
    InspectorBody(vm, report, onCopy = {
        val text = report?.let(CrashInspector::formatText) ?: ""
        ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("aemu-crash", text))
        Toast.makeText(ctx, "Crash report copied", Toast.LENGTH_SHORT).show()
    }, onClose = onClose)
}

@Composable
private fun InspectorBody(vm: GuestVm, report: CrashInspector.CrashReport?, onCopy: () -> Unit, onClose: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = Color(0xF5111318), contentColor = Color(0xFFE6E8EE)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.BugReport, null, tint = Color(0xFFFF8A65))
                Text("Live Crash Inspector", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Surface(shape = CircleShape, color = Color(0xFF263238), contentColor = Color(0xFF80CBC4)) {
                    Text(vm.img.engineBadge, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                }
                IconButton(onClick = onCopy) { Icon(Icons.Rounded.ContentCopy, "Copy report") }
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close") }
            }
            Text("AEmulator Evo · ${vm.img.displayVersion} · ${vm.img.abi}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EA7B8))
            Spacer(Modifier.height(10.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (report == null) {
                    Text("Scanning VM logs…", color = Color(0xFF9EA7B8))
                } else {
                    if (report.issues.isEmpty()) {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A2B22))) {
                            Text("No fatal issues detected yet. Watching live logs…", Modifier.padding(12.dp), color = Color(0xFFA5D6A7))
                        }
                    } else {
                        report.issues.forEach { issue ->
                            val bg = when (issue.severity) {
                                CrashInspector.Severity.ERROR -> Color(0xFF331B1E)
                                CrashInspector.Severity.WARN -> Color(0xFF332A16)
                                CrashInspector.Severity.INFO -> Color(0xFF1B2733)
                            }
                            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = bg)) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(issue.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                    Text(issue.detail, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD0D5DD))
                                    Text("Hint: ${issue.hint}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF80CBC4))
                                }
                            }
                        }
                    }
                    if (report.crashedServices.isNotEmpty()) {
                        Text("Crashed services: ${report.crashedServices.joinToString()}", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFFAB91))
                    }
                    if (report.rawExcerpt.isNotBlank()) {
                        Text(report.rawExcerpt, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp, color = Color(0xFFB0BEC5))
                    }
                }
            }
        }
    }
}
