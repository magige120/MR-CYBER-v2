package com.privateagent.private_agent.ui.dialogs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.privateagent.private_agent.data.model.ChargingTelemetry
import com.privateagent.private_agent.data.model.NetworkAuditReport
import com.privateagent.private_agent.data.model.OpticalSolveMode
import com.privateagent.private_agent.data.model.OpticalSolveResult
import com.privateagent.private_agent.data.model.PolyglotMessage
import com.privateagent.private_agent.services.AirspaceRadarService
import com.privateagent.private_agent.ui.components.GlassCard
import com.privateagent.private_agent.ui.components.GlassPill
import com.privateagent.private_agent.ui.components.StatusChip
import com.privateagent.private_agent.ui.theme.JarvisColors

@Composable
fun ArcReactorChargingDialog(
    telemetry: ChargingTelemetry,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Arc Reactor Telemetry") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(modifier = Modifier.size(160.dp)) {
                    val stroke = 14f
                    val inset = stroke
                    val sz = Size(size.width - inset * 2, size.height - inset * 2)
                    drawArc(
                        color = JarvisColors.Slate700,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = sz,
                        style = Stroke(stroke)
                    )
                    drawArc(
                        color = if (telemetry.batteryPercent > 20) JarvisColors.ArcCyan else JarvisColors.Danger,
                        startAngle = -90f,
                        sweepAngle = (telemetry.batteryPercent / 100f) * 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = sz,
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "${telemetry.batteryPercent}%",
                    style = MaterialTheme.typography.displayLarge,
                    color = JarvisColors.ArcCyan
                )
                Spacer(Modifier.height(6.dp))
                Text("${telemetry.powerSource} • ${"%.1f".format(telemetry.wattageEstimate)} W", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text("Temp: ${"%.1f".format(telemetry.temperatureC)}°C • ${telemetry.voltageMv} mV • ${telemetry.health}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun AirGesturesDialog(
    lastGesture: String?,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Air Gestures HUD") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(
                    label = if (enabled) "Sensor Armed" else "Standby",
                    color = if (enabled) JarvisColors.Emerald else JarvisColors.Warning
                )
                Text("Uses the hardware proximity sensor above the screen:", style = MaterialTheme.typography.bodySmall)
                Text("• Single Wave — Toggle Voice Listening", style = MaterialTheme.typography.bodyMedium)
                Text("• Double Wave — Silence TTS Output", style = MaterialTheme.typography.bodyMedium)
                Text("• Palm Hover (0.7s) — Open this HUD", style = MaterialTheme.typography.bodyMedium)
                if (!lastGesture.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Last detected: $lastGesture", style = MaterialTheme.typography.labelMedium, color = JarvisColors.ArcCyan)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onToggle(!enabled) }) {
                Text(if (enabled) "Disable" else "Enable")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun PolyglotDiplomatDialog(
    messages: List<PolyglotMessage>,
    onTranslate: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    var fromLang by remember { mutableStateOf("English") }
    var toLang by remember { mutableStateOf("Spanish") }
    val langs = listOf("English", "Spanish", "French", "German", "Japanese", "Arabic")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Polyglot Diplomat") },
        text = {
            Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Target Language", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    langs.take(3).forEach { l ->
                        GlassPill(l, selected = toLang == l, onClick = { toLang = l }, modifier = Modifier.weight(1f))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    langs.drop(3).forEach { l ->
                        GlassPill(l, selected = toLang == l, onClick = { toLang = l }, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Phrase to translate") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (input.isNotBlank()) {
                            onTranslate(input, fromLang, toLang)
                            input = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Translate & Speak") }
                messages.take(5).forEach { m ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("${m.fromLang} → ${m.toLang}", style = MaterialTheme.typography.labelSmall, color = JarvisColors.ArcCyan)
                        Text(m.original, style = MaterialTheme.typography.bodySmall)
                        Text(m.translated, style = MaterialTheme.typography.bodyMedium, color = JarvisColors.Emerald)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun OpticalSolverDialog(
    result: OpticalSolveResult?,
    onSolve: (OpticalSolveMode, String) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableStateOf(OpticalSolveMode.MATH) }
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Optical Solver") },
        text = {
            Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OpticalSolveMode.entries.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { m ->
                                GlassPill(m.label.substringBefore(" /"), selected = mode == m, onClick = { mode = m }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Paste equation, code, or passage") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { if (text.isNotBlank()) onSolve(mode, text) },
                    enabled = text.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Solve with AI")
                }
                if (result != null) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = JarvisColors.ArcCyan.copy(alpha = 0.5f)) {
                        Text(result.solution, style = MaterialTheme.typography.titleSmall, color = JarvisColors.ArcCyan)
                        result.steps.forEach { s ->
                            Spacer(Modifier.height(4.dp))
                            Text(s, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun AirspaceRadarDialog(
    scan: AirspaceRadarService.AirspaceScanResult?,
    onScan: () -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(Unit) { if (scan == null) onScan() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Airspace & ISS Radar") },
        text = {
            Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (scan == null) {
                    Text("Scanning overhead transponders & ISS orbit…", style = MaterialTheme.typography.bodyMedium)
                } else {
                    StatusChip(scan.sourceNote, JarvisColors.ArcCyan)
                    scan.iss?.let { iss ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = JarvisColors.SolarGold.copy(alpha = 0.5f)) {
                            Text(iss.name, style = MaterialTheme.typography.titleSmall, color = JarvisColors.SolarGold)
                            Text("Alt: ${iss.altitudeKm} km • Range: ${"%.0f".format(iss.distanceKm)} km", style = MaterialTheme.typography.bodySmall)
                            Text("Lat ${"%.2f".format(iss.latitude)}, Lon ${"%.2f".format(iss.longitude)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    scan.aircraft.take(8).forEach { ac ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("${ac.callsign} (${ac.country})", style = MaterialTheme.typography.titleSmall)
                            Text("${ac.altitudeM}m • ${ac.velocityMs} m/s • ${"%.1f".format(ac.distanceKm)} km away", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = { OutlinedButton(onClick = onScan) { Text("Rescan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun NetworkAuditDialog(
    report: NetworkAuditReport?,
    onScan: () -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(Unit) { if (report == null) onScan() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("LAN Security Audit") },
        text = {
            Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (report == null) {
                    Text("Inspecting local subnet & common TCP ports…", style = MaterialTheme.typography.bodyMedium)
                } else {
                    StatusChip(report.subnet, JarvisColors.Emerald)
                    Text(report.summary, style = MaterialTheme.typography.bodySmall)
                    report.devices.forEach { dev ->
                        val color = when (dev.riskLevel) {
                            "Elevated" -> JarvisColors.Danger
                            "Review" -> JarvisColors.Warning
                            else -> JarvisColors.Emerald
                        }
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = color.copy(alpha = 0.45f)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(dev.hostname, style = MaterialTheme.typography.titleSmall)
                                StatusChip(dev.riskLevel, color)
                            }
                            Text("${dev.ip} • ${dev.mac}", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = if (dev.openPorts.isEmpty()) "No flagged ports open" else "Open ports: ${dev.openPorts.joinToString()}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { OutlinedButton(onClick = onScan) { Text("Rescan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
