package app.aemu

import app.aemu.core.CrashInspector
import app.aemu.core.Engine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineRoutingTest {

    @Test
    fun versionFirstEngineRouting() {
        // Android 8+ (API 26+) always routes to N64 regardless of bitness (e.g. Redmi 9A 32-bit Android 11)
        assertEquals(Engine.N64, Engine.select(api = 30, abi = "armeabi-v7a"))
        assertEquals(Engine.N64, Engine.select(api = 26, abi = "armeabi-v7a"))
        assertEquals(Engine.N64, Engine.select(api = 34, abi = "arm64-v8a"))

        // Android 5-7 checks bitness second
        assertEquals(Engine.N64, Engine.select(api = 23, abi = "arm64-v8a"))
        assertEquals(Engine.KK, Engine.select(api = 23, abi = "armeabi-v7a"))
        assertEquals(Engine.KK, Engine.select(api = 21, abi = "armeabi-v7a"))

        // Android 2.3-4.4 uses KK or legacy GB (<4.0)
        assertEquals(Engine.KK, Engine.select(api = 19, abi = "armeabi-v7a"))
        assertEquals(Engine.GB, Engine.select(api = 10, abi = "armeabi-v7a", legacyEngine = true))
        assertEquals(Engine.KK, Engine.select(api = 10, abi = "armeabi-v7a", legacyEngine = false))
    }

    @Test
    fun crashInspectorDetectsLinkerBinderAndSignal() {
        val report = CrashInspector.analyzeLogs(
            engineLabel = "N64 · 32-bit",
            api = 30,
            guestAbi = "armeabi-v7a",
            hostAbis = listOf("x86_64", "arm64-v8a"),
            failure = "zygote exited (code 1)",
            aemuLines = listOf("18:36:44 · zygote exited, code 1", "18:36:48 service installd crashed (code 134), restarting (1/12)"),
            serviceLogs = mapOf(
                "zygote" to """CANNOT LINK EXECUTABLE "/system/bin/app_process": library "libandroidicu.so" not found""",
                "servicemanager" to "Binder driver '/dev/binder' could not be opened. Terminating.\nFatal signal 6 (SIGABRT)",
            ),
        )
        assertNotNull(report.hostArchWarning)
        assertTrue(report.crashedServices.containsAll(listOf("zygote", "installd")))
        assertTrue(report.issues.any { it.title.contains("missing library") })
        assertTrue(report.issues.any { it.title.contains("/dev/binder") })
        assertTrue(report.issues.any { it.title.contains("SIGABRT") })
    }
}
