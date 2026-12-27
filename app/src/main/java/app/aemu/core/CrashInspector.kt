package app.aemu.core

import android.os.Build
import java.io.File

/**
 * Live Crash Inspector (AEmulator Evo): анализирует логи ВМ и сервисов в реальном времени,
 * выделяя понятную причину падения и подсказку вместо молчаливого выхода.
 */
object CrashInspector {

    enum class Severity { ERROR, WARN, INFO }

    data class CrashIssue(
        val title: String,
        val detail: String,
        val hint: String,
        val severity: Severity = Severity.ERROR,
    )

    data class CrashReport(
        val engineLabel: String,
        val hostArchWarning: String?,
        val issues: List<CrashIssue>,
        val crashedServices: List<String>,
        val rawExcerpt: String,
    ) {
        val headline: String? get() = issues.firstOrNull()?.title ?: hostArchWarning
    }

    private val CORE_LOGS = listOf(
        "zygote", "zygote64", "surfaceflinger", "servicemanager", "hwservicemanager",
        "installd", "netd", "apexd", "mediaserver", "keystore", "binderd",
    )

    fun inspect(
        paths: VmPaths,
        img: GuestImage,
        failure: String? = null,
        recentLog: List<String> = emptyList(),
    ): CrashReport {
        val aemuLines = if (recentLog.isNotEmpty()) recentLog else tailLines(File(paths.bin, "aemu.log"), 140)
        val serviceLogs = LinkedHashMap<String, String>()
        val crashed = extractCrashedServices(aemuLines)
        val targets = (CORE_LOGS + crashed).distinct().take(18)
        for (name in targets) {
            val f = File(paths.bin, "$name.log")
            if (f.isFile && f.length() > 0) serviceLogs[name] = tailLines(f, 35).joinToString("\n")
        }
        val abis = runCatching { Build.SUPPORTED_ABIS.toList() }.getOrDefault(emptyList())
        return analyzeLogs(img.engineBadge, img.api, img.abi, abis, failure, aemuLines, serviceLogs)
    }

    fun analyzeLogs(
        engineLabel: String,
        api: Int,
        guestAbi: String,
        hostAbis: List<String>,
        failure: String?,
        aemuLines: List<String>,
        serviceLogs: Map<String, String>,
    ): CrashReport {
        val issues = ArrayList<CrashIssue>()
        val hostWarn = if (hostAbis.isNotEmpty() && hostAbis.firstOrNull() != "arm64-v8a" &&
            hostAbis.any { it.startsWith("x86") }
        ) {
            "x86 host (${hostAbis.first()}): ARM64 binaries run via binary translation and may crash"
        } else null
        if (hostWarn != null) {
            issues += CrashIssue("Non-ARM64 host detected", hostWarn, "Run on a real arm64-v8a Android device for native/QEMU execution.", Severity.WARN)
        }
        val crashed = extractCrashedServices(aemuLines)
        detectPatterns(issues, api, guestAbi, failure, serviceLogs)
        val excerpt = buildExcerpt(failure, aemuLines, serviceLogs)
        return CrashReport(engineLabel, hostWarn, issues.distinctBy { it.title + it.detail }, crashed, excerpt)
    }

    private val RE_LINK = Regex("""CANNOT LINK EXECUTABLE "([^"]+)": (.+)""")
    private val RE_EXIT = Regex("""[·\s]([A-Za-z0-9._-]+) exited, code (\d+)""")
    private val RE_CRASH_SVC = Regex("""service ([A-Za-z0-9._-]+) crashed \(code (\d+)\)""")
    private val RE_SIG = Regex("""(?:Fatal signal|uncaught target signal|signal)\s+(\d+)\s*\(([^)]+)\)""")

    private fun detectPatterns(
        issues: MutableList<CrashIssue>, api: Int, guestAbi: String, failure: String?, logs: Map<String, String>,
    ) {
        if (!failure.isNullOrBlank()) {
            issues += CrashIssue("VM stopped: $failure", "API $api ($guestAbi)", "Inspect failing service logs below or retry boot.")
        }
        for ((svc, text) in logs) {
            RE_LINK.find(text)?.let { m ->
                issues += CrashIssue(
                    "$svc: missing library",
                    "${m.groupValues[1]} → ${m.groupValues[2].take(140)}",
                    "Check APEX/linkerconfig namespaces (Android 10+ requires N64 kernel)."
                )
            }
            if ("Binder driver '/dev/binder' could not be opened" in text || "binderd failed" in text) {
                issues += CrashIssue(
                    "$svc: /dev/binder failed",
                    "Guest cannot open /dev/binder.",
                    "Binder protocol mismatch — Android 8+ firmware must run under N64."
                )
            }
            RE_SIG.find(text)?.let { m ->
                issues += CrashIssue(
                    "$svc: ${m.groupValues[2]} (signal ${m.groupValues[1]})",
                    text.lineSequence().firstOrNull { "pc " in it || "fault addr" in it || "SIG" in it }?.trim()?.take(140) ?: svc,
                    "Native crash inside guest service '$svc'."
                )
            }
            if ("cannot load the linker /system/bin/linker64" in text) {
                issues += CrashIssue(
                    "$svc: missing 64-bit linker64",
                    "64-bit engine HAL cannot start without /system/bin/linker64.",
                    "AEmulator Evo host64 shim should provide host linker64 + bionic."
                )
            }
            if ("WATCHDOG KILLING SYSTEM PROCESS" in text) {
                issues += CrashIssue(
                    "$svc: SystemServer Watchdog timeout",
                    text.lineSequence().firstOrNull { "at com.android.server." in it }?.trim()?.take(140) ?: "Blocked on main thread",
                    "A required HAL service did not answer within 60 seconds."
                )
            }
            if ("linkerconfig" in text && ("exit " in text || "error" in text.lowercase())) {
                issues += CrashIssue("linkerconfig warning", text.lines().first().take(140), "Namespace generation failed for APEX libs.", Severity.WARN)
            }
        }
    }

    private fun extractCrashedServices(lines: List<String>): List<String> =
        lines.mapNotNull { l ->
            RE_CRASH_SVC.find(l)?.groupValues?.get(1) ?: RE_EXIT.find(l)?.takeIf { it.groupValues[2] != "0" }?.groupValues?.get(1)
        }.distinct()

    private fun buildExcerpt(failure: String?, aemuLines: List<String>, logs: Map<String, String>): String = buildString {
        if (!failure.isNullOrBlank()) appendLine("Failure: $failure")
        logs.entries.take(5).forEach { (k, v) ->
            appendLine("--- $k.log ---")
            appendLine(v.lines().takeLast(6).joinToString("\n"))
        }
        if (aemuLines.isNotEmpty()) {
            appendLine("--- aemu.log (tail) ---")
            appendLine(aemuLines.takeLast(12).joinToString("\n"))
        }
    }.trim()

    private fun tailLines(f: File, max: Int): List<String> = runCatching {
        if (!f.isFile) emptyList() else f.readLines().takeLast(max)
    }.getOrDefault(emptyList())

    fun formatText(r: CrashReport): String = buildString {
        appendLine("AEmulator Evo Crash Report (${r.engineLabel})")
        r.hostArchWarning?.let { appendLine("Host: $it") }
        if (r.crashedServices.isNotEmpty()) appendLine("Crashed: ${r.crashedServices.joinToString()}")
        r.issues.forEach { appendLine("[${it.severity}] ${it.title}: ${it.detail} | Hint: ${it.hint}") }
        if (r.rawExcerpt.isNotBlank()) { appendLine(); appendLine(r.rawExcerpt) }
    }.trim()
}
