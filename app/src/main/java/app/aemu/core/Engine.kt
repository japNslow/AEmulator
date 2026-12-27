package app.aemu.core

/**
 * Набор движка: хостовые исполняемые файлы (лежат в nativeLibraryDir как lib*.so)
 * и гостевые файлы (32-битный ARM, копируются в дерево прошивки из assets/engines/<id>).
 *
 * GB — Android 2.x (Gingerbread/Froyo): GL рисуется в pbuffer и читается в fb0, binder и GL-сервер
 *      живут в отдельных процессах-«слотах» приложения.
 * KK — Android 4.x и новее: GL-мост работает прямо в процессе приложения и рисует в Surface.
 */
enum class Engine(
    val id: String,
    val title: String,
    val qemu: String,
    val binderd: String,
    val glserverd: String,
    val runner: String,
    /** гостевая реализация EGL/GLES: имя в assets → имя в /system/lib/egl */
    val guestGles: String,
) {
    GB(
        id = "gb",
        title = "Fallback for 2.x",
        qemu = "libqemu_gb.so",
        binderd = "libbinderd_gb.so",
        glserverd = "libglserverd_gb.so",
        runner = "libdhdrun_gb.so",
        guestGles = "libGLES_dhd.so",
    ),
    KK(
        id = "kk",
        title = "Universal (2.3–7.x)",
        qemu = "libqemu_kk.so",
        binderd = "libbinderd_kk.so",
        glserverd = "libglserverd_kk.so",
        runner = "libdhdrun_kk.so",
        guestGles = "libGLES.so",
    ),
    /** arm64 firmware on an arm64 phone: the guest's own code runs natively (native/guest64), no translator. */
    N64(
        id = "n64",
        title = "Native arm64",
        qemu = "",      // per Android generation: see Kernel64
        binderd = "",
        glserverd = "",
        runner = "",
        guestGles = "",
    );

    companion object {
        /**
         * Выбор движка: сначала смотрим на версию Android, потом на разрядность.
         * - Android 8.0+ (API 26+, Treble/APEX): всегда N64 (64-бит нативно, 32-бит через встроенный qemu-arm).
         * - Android 5.0–7.x (API 21..25): N64 для arm64-v8a, KK для 32-битных прошивок.
         * - Android 2.3–4.4 (API < 21): GB при включённом legacyEngine (< 4.0), иначе KK.
         */
        fun select(api: Int, abi: String, legacyEngine: Boolean = false): Engine = when {
            api >= 26 -> N64
            api >= 21 && abi == "arm64-v8a" -> N64
            legacyEngine && api < 14 -> GB
            else -> KK
        }

        fun forApi(api: Int): Engine = if (api >= 26) N64 else KK
        fun byId(id: String?): Engine = entries.firstOrNull { it.id == id } ?: KK
    }
}
