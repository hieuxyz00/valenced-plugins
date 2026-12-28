@file:JvmName("DisplayNameFonts")

package app.valenced.hieuxyz.displaynamefonts

import android.content.res.AssetManager
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.widget.Toast
import app.valenced.bridge.asDelegate
import app.valenced.plugins.plugin
import app.valenced.xposed.api.registerNativeAsyncMethod
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import org.luckypray.dexkit.wrap.DexMethod
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.net.HttpURLConnection
import java.net.URL

private const val FONTPACK_VERSION = "2"

private data class FontMetrics(
    val unitsPerEm: Int,
    val weightClass: Int,
    val hheaAscender: Int,
    val hheaDescender: Int,
    val hheaLineGap: Int,
    val typoAscender: Int,
    val typoDescender: Int,
    val typoLineGap: Int,
    val winAscent: Int,
    val winDescent: Int,
)

private data class FontEntry(
    val fileName: String,
    val displayName: String,
    val url: String,
    val officialSize: Long,
    val metrics: FontMetrics,
)

private val DISPLAY_NAME_FONTS = listOf(
    FontEntry(
        fileName = "Sakura-Normal.ttf",
        displayName = "Sakura Normal",
        url = "https://fonts.gstatic.com/s/cherrybombone/v11/y83DW4od1h6KlV3c6JJhRhGOdhrKDA.ttf",
        officialSize = 60196L,
        metrics = FontMetrics(1000, 400, 1018, -316, 0, 1018, -316, 0, 1018, 316),
    ),
    FontEntry(
        fileName = "Jellybean-Normal.ttf",
        displayName = "Jellybean Normal",
        url = "https://fonts.gstatic.com/s/chicle/v27/lJwG-pw9i2dqU-BDyQ.ttf",
        officialSize = 34932L,
        metrics = FontMetrics(1000, 400, 1018, -316, 0, 1018, -316, 0, 1018, 316),
    ),
    FontEntry(
        fileName = "Modern-Medium.ttf",
        displayName = "Modern Medium",
        url = "https://fonts.gstatic.com/s/museomoderno/v29/zrf30HnU0_7wWdMrFcWqSEXPVyEaWJ55pTleMmREuew.ttf",
        officialSize = 40392L,
        metrics = FontMetrics(1086, 500, 1106, -343, 0, 1106, -343, 0, 1106, 343),
    ),
    FontEntry(
        fileName = "Medieval-Normal.ttf",
        displayName = "Medieval Normal",
        url = "https://www.typedump.com/fonts/Neo-castel.ttf",
        officialSize = 13224L,
        metrics = FontMetrics(1024, 400, 1042, -324, 0, 1042, -324, 333, 1042, 324),
    ),
    FontEntry(
        fileName = "8Bit-Normal.ttf",
        displayName = "8Bit Normal",
        url = "https://fonts.gstatic.com/s/pixelifysans/v3/CHy2V-3HFUT7aC4iv1TxGDR9DHEserHN25py2TTp0H1Y.ttf",
        officialSize = 27664L,
        metrics = FontMetrics(1000, 500, 1018, -316, 0, 1018, -316, 0, 1018, 316),
    ),
    FontEntry(
        fileName = "Vampyre-Normal.ttf",
        displayName = "Vampyre Normal",
        url = "https://raw.githubusercontent.com/collletttivo/sinistre/main/fonts/Sinistre-Regular.ttf",
        officialSize = 55884L,
        metrics = FontMetrics(1000, 110, 1018, -316, 80, 1018, -316, 80, 1018, 316),
    ),
    FontEntry(
        fileName = "Tempo-SemiBold.ttf",
        displayName = "Tempo SemiBold",
        url = "https://fonts.gstatic.com/s/zillaslab/v12/dFa5ZfeM_74wlPZtksIFYuUe2HQ.ttf",
        officialSize = 96484L,
        metrics = FontMetrics(1000, 600, 1018, -316, 0, 1018, -316, 200, 1018, 316),
    ),
    FontEntry(
        fileName = "MonkeyBars-Bold.ttf",
        displayName = "Monkey Bars Bold",
        url = "https://fonts.gstatic.com/s/playpensans/v22/dg43_pj1p6gXP0gzAZgm4c8XQArSU7ACQSn4IhNmunQ.ttf",
        officialSize = 750116L,
        metrics = FontMetrics(1100, 700, 1120, -348, 0, 1120, -348, 0, 1120, 348),
    ),
    FontEntry(
        fileName = "Mainframe-Bold.ttf",
        displayName = "Mainframe Bold",
        url = "https://fonts.gstatic.com/s/orbitron/v35/yMJMMIlzdpvBhQQL_SC3X9yhF25-T1ny_Cmxpg.ttf",
        officialSize = 18200L,
        metrics = FontMetrics(1220, 700, 1242, -386, 0, 1242, -386, 0, 1242, 386),
    ),
    FontEntry(
        fileName = "Headbang-Normal.ttf",
        displayName = "Headbang Normal",
        url = "https://fonts.gstatic.com/s/newrocker/v17/MwQzbhjp3-HImzcCU_cJkGM.ttf",
        officialSize = 167680L,
        metrics = FontMetrics(1000, 400, 1018, -316, 0, 1018, -316, 0, 1018, 316),
    ),
    FontEntry(
        fileName = "Journal-Bold.ttf",
        displayName = "Journal Bold",
        url = "https://fonts.gstatic.com/s/kalam/v18/YA9Qr0Wd4kDdMtDqHQLL.ttf",
        officialSize = 460488L,
        metrics = FontMetrics(1000, 700, 1048, -286, 0, 1048, -286, 0, 1048, 286),
    ),
    FontEntry(
        fileName = "Pricedown-Bold.ttf",
        displayName = "Pricedown Bold",
        url = "https://raw.githubusercontent.com/alextwothousand/pricedown-font-web/master/pricedown.otf",
        officialSize = 56464L,
        metrics = FontMetrics(1000, 700, 1018, -316, 0, 1018, -316, 200, 1018, 316),
    ),
)

private val FONT_BY_NAME = DISPLAY_NAME_FONTS.associateBy { it.fileName }

private val FONT_BY_PREFIX = DISPLAY_NAME_FONTS.associateBy {
    it.fileName.substringBefore('-') + '-'
}

private fun hasValidFontHeader(file: File): Boolean {
    if (!file.isFile || file.length() < 12L) return false
    return runCatching {
        val header = ByteArray(4)
        file.inputStream().use { input ->
            if (input.read(header) != 4) return@runCatching false
        }
        (header[0] == 0.toByte() && header[1] == 1.toByte() && header[2] == 0.toByte() && header[3] == 0.toByte()) ||
            (header[0] == 'O'.code.toByte() && header[1] == 'T'.code.toByte() && header[2] == 'T'.code.toByte() && header[3] == 'O'.code.toByte()) ||
            (header[0] == 't'.code.toByte() && header[1] == 'r'.code.toByte() && header[2] == 'u'.code.toByte() && header[3] == 'e'.code.toByte()) ||
            (header[0] == 't'.code.toByte() && header[1] == 't'.code.toByte() && header[2] == 'c'.code.toByte() && header[3] == 'f'.code.toByte())
    }.getOrDefault(false)
}

private fun readUInt16BE(data: ByteArray, offset: Int): Int {
    return ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
}

private fun readInt16BE(data: ByteArray, offset: Int): Int {
    return readUInt16BE(data, offset).toShort().toInt()
}

private fun readUInt32BE(data: ByteArray, offset: Int): Long {
    return ((data[offset].toLong() and 0xFFL) shl 24) or
        ((data[offset + 1].toLong() and 0xFFL) shl 16) or
        ((data[offset + 2].toLong() and 0xFFL) shl 8) or
        (data[offset + 3].toLong() and 0xFFL)
}

private fun writeUInt16BE(data: ByteArray, offset: Int, value: Int) {
    data[offset] = ((value ushr 8) and 0xFF).toByte()
    data[offset + 1] = (value and 0xFF).toByte()
}

private fun writeInt16BE(data: ByteArray, offset: Int, value: Int) {
    writeUInt16BE(data, offset, value and 0xFFFF)
}

private fun writeUInt32BE(data: ByteArray, offset: Int, value: Long) {
    data[offset] = ((value ushr 24) and 0xFFL).toByte()
    data[offset + 1] = ((value ushr 16) and 0xFFL).toByte()
    data[offset + 2] = ((value ushr 8) and 0xFFL).toByte()
    data[offset + 3] = (value and 0xFFL).toByte()
}

private fun calcTableChecksum(data: ByteArray, offset: Int, length: Int): Long {
    var sum = 0L
    val end = offset + length
    var i = offset
    while (i < end) {
        val word = if (i + 4 <= end) {
            readUInt32BE(data, i)
        } else {
            val b0 = (data[i].toLong() and 0xFFL) shl 24
            val b1 = if (i + 1 < end) (data[i + 1].toLong() and 0xFFL) shl 16 else 0L
            val b2 = if (i + 2 < end) (data[i + 2].toLong() and 0xFFL) shl 8 else 0L
            val b3 = if (i + 3 < end) (data[i + 3].toLong() and 0xFFL) else 0L
            b0 or b1 or b2 or b3
        }
        sum = (sum + word) and 0xFFFFFFFFL
        i += 4
    }
    return sum
}

private data class SfntTable(
    val recordOffset: Int,
    val offset: Int,
    val length: Int,
)

private fun parseSfntTables(data: ByteArray): Map<String, SfntTable>? {
    if (data.size < 12) return null
    val isTtf = data[0] == 0.toByte() && data[1] == 1.toByte() && data[2] == 0.toByte() && data[3] == 0.toByte()
    val isOtf = data[0] == 'O'.code.toByte() && data[1] == 'T'.code.toByte() && data[2] == 'T'.code.toByte() && data[3] == 'O'.code.toByte()
    val isTrue = data[0] == 't'.code.toByte() && data[1] == 'r'.code.toByte() && data[2] == 'u'.code.toByte() && data[3] == 'e'.code.toByte()
    if (!isTtf && !isOtf && !isTrue) return null

    val numTables = readUInt16BE(data, 4)
    if (data.size < 12 + numTables * 16) return null

    val tables = mutableMapOf<String, SfntTable>()
    for (i in 0 until numTables) {
        val rec = 12 + i * 16
        val tag = String(data, rec, 4, Charsets.US_ASCII)
        val offset = readUInt32BE(data, rec + 8).toInt()
        val length = readUInt32BE(data, rec + 12).toInt()
        if (offset < 0 || length < 0 || offset.toLong() + length.toLong() > data.size.toLong()) {
            return null
        }
        tables[tag] = SfntTable(rec, offset, length)
    }
    return tables
}

private fun normalizeFontFile(file: File, metrics: FontMetrics): Boolean {
    return runCatching {
        val data = file.readBytes()
        val tables = parseSfntTables(data) ?: return@runCatching false
        val head = tables["head"] ?: return@runCatching false
        val hhea = tables["hhea"] ?: return@runCatching false
        val os2 = tables["OS/2"] ?: return@runCatching false
        if (head.length < 54 || hhea.length < 36 || os2.length < 78) return@runCatching false

        val isOtf = data[0] == 'O'.code.toByte() && data[1] == 'T'.code.toByte() && data[2] == 'T'.code.toByte() && data[3] == 'O'.code.toByte()
        if (!isOtf) {
            writeUInt16BE(data, head.offset + 18, metrics.unitsPerEm)
        }

        writeInt16BE(data, hhea.offset + 4, metrics.hheaAscender)
        writeInt16BE(data, hhea.offset + 6, metrics.hheaDescender)
        writeInt16BE(data, hhea.offset + 8, metrics.hheaLineGap)

        writeUInt16BE(data, os2.offset + 4, metrics.weightClass)
        writeInt16BE(data, os2.offset + 68, metrics.typoAscender)
        writeInt16BE(data, os2.offset + 70, metrics.typoDescender)
        writeInt16BE(data, os2.offset + 72, metrics.typoLineGap)
        writeUInt16BE(data, os2.offset + 74, metrics.winAscent)
        writeUInt16BE(data, os2.offset + 76, metrics.winDescent)

        writeUInt32BE(data, hhea.recordOffset + 4, calcTableChecksum(data, hhea.offset, hhea.length))
        writeUInt32BE(data, os2.recordOffset + 4, calcTableChecksum(data, os2.offset, os2.length))

        writeUInt32BE(data, head.offset + 8, 0L)
        writeUInt32BE(data, head.recordOffset + 4, calcTableChecksum(data, head.offset, head.length))
        val wholeChecksum = calcTableChecksum(data, 0, data.size)
        val adjustment = (0xB1B0AFBAL - wholeChecksum) and 0xFFFFFFFFL
        writeUInt32BE(data, head.offset + 8, adjustment)

        file.writeBytes(data)
        true
    }.getOrDefault(false)
}

private fun isFontMetricsNormalized(file: File, metrics: FontMetrics): Boolean {
    if (!hasValidFontHeader(file)) return false
    return runCatching {
        val data = file.readBytes()
        val tables = parseSfntTables(data) ?: return@runCatching false
        val head = tables["head"] ?: return@runCatching false
        val hhea = tables["hhea"] ?: return@runCatching false
        if (head.length < 54 || hhea.length < 36) return@runCatching false
        val isOtf = data[0] == 'O'.code.toByte() && data[1] == 'T'.code.toByte() && data[2] == 'T'.code.toByte() && data[3] == 'O'.code.toByte()
        val upmOk = isOtf || readUInt16BE(data, head.offset + 18) == metrics.unitsPerEm
        val ascOk = readInt16BE(data, hhea.offset + 4) == metrics.hheaAscender
        val descOk = readInt16BE(data, hhea.offset + 6) == metrics.hheaDescender
        upmOk && ascOk && descOk
    }.getOrDefault(false)
}

private fun canonicalFontName(rawName: String): String? {
    val fileName = if (rawName.endsWith(".ttf")) rawName else "$rawName.ttf"
    if (fileName in FONT_BY_NAME) return fileName
    val dashIndex = fileName.indexOf('-')
    if (dashIndex <= 0) return null
    return FONT_BY_PREFIX[fileName.substring(0, dashIndex + 1)]?.fileName
}

private fun resolveDisplayNameFontFile(
    overrideDir: File,
    officialFontDir: File,
    downloadedDir: File,
    rawName: String,
): File? {
    val targetName = canonicalFontName(rawName) ?: return null
    val overrideFile = File(overrideDir, targetName)
    if (hasValidFontHeader(overrideFile)) return overrideFile
    val officialFile = File(officialFontDir, targetName)
    if (hasValidFontHeader(officialFile)) return officialFile
    val downloadedFile = File(downloadedDir, targetName)
    if (hasValidFontHeader(downloadedFile)) return downloadedFile
    return null
}

private fun downloadAndNormalizeFont(entry: FontEntry, fontDir: File): Boolean {
    val target = File(fontDir, entry.fileName)
    val tmp = File(fontDir, "${entry.fileName}.tmp")
    var ok = false
    runCatching {
        val conn = (URL(entry.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                }
                if (hasValidFontHeader(tmp)) {
                    normalizeFontFile(tmp, entry.metrics)
                    if (hasValidFontHeader(tmp)) {
                        if (target.exists()) target.delete()
                        ok = tmp.renameTo(target)
                        if (!ok) {
                            tmp.copyTo(target, overwrite = true)
                            tmp.delete()
                            ok = hasValidFontHeader(target)
                        }
                    }
                }
            }
            if (!ok) tmp.delete()
        } finally {
            conn.disconnect()
        }
    }.onFailure {
        tmp.delete()
    }
    return ok
}

private fun buildFontStatusMap(
    entry: FontEntry,
    overrideDir: File,
    officialFontDir: File,
    downloadedDir: File,
): Map<String, Any?> {
    val overrideFile = File(overrideDir, entry.fileName)
    val officialFile = File(officialFontDir, entry.fileName)
    val downloadedFile = File(downloadedDir, entry.fileName)

    val hasOverride = hasValidFontHeader(overrideFile)
    val hasOfficial = hasValidFontHeader(officialFile)
    val hasDownloaded = hasValidFontHeader(downloadedFile)

    val source: String
    val activeFile: File?
    when {
        hasOverride -> {
            source = "override"
            activeFile = overrideFile
        }
        hasOfficial -> {
            source = "official"
            activeFile = officialFile
        }
        hasDownloaded -> {
            source = "downloaded"
            activeFile = downloadedFile
        }
        else -> {
            source = "missing"
            activeFile = null
        }
    }

    val metricsNormalized = when (source) {
        "official" -> true
        "downloaded" -> isFontMetricsNormalized(downloadedFile, entry.metrics)
        else -> false
    }

    return mapOf(
        "fileName" to entry.fileName,
        "displayName" to entry.displayName,
        "source" to source,
        "sizeBytes" to (activeFile?.length() ?: 0L),
        "expectedBytes" to entry.officialSize,
        "metricsNormalized" to metricsNormalized,
        "hasOfficial" to hasOfficial,
        "hasOverride" to hasOverride,
        "hasDownloaded" to hasDownloaded,
        "url" to entry.url,
    )
}

@Suppress("UNUSED")
val displayNameFonts = plugin {
    val unhooks = mutableListOf<XC_MethodHook.Unhook>()
    var fontsReadyField: Field? = null
    var previousReady = false
    var downloadThread: Thread? = null
    var hookActive = false
    val mainHandler = Handler(Looper.getMainLooper())

    start {
        fun showFontToast(message: String) {
            withAppContext { ctx ->
                mainHandler.post {
                    runCatching {
                        Toast.makeText(ctx.applicationContext ?: ctx, message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        if (startedLate) {
            requireReload()
        }

        val fontDir = File(storageDir, "fonts").apply { mkdirs() }
        val overrideDir = File(storageDir, "overrides").apply { mkdirs() }
        val versionFile = File(fontDir, ".version")
        var officialFontDir = File(appInfo.dataDir, "no_backup/asset_packs/fonts/fonts")
        withAppContext { ctx ->
            officialFontDir = File(ctx.noBackupFilesDir, "asset_packs/fonts/fonts")
        }

        fun syncFontsReadyField() {
            val anyReady = DISPLAY_NAME_FONTS.any { entry ->
                resolveDisplayNameFontFile(overrideDir, officialFontDir, fontDir, entry.fileName) != null
            }
            if (anyReady) {
                runCatching { fontsReadyField?.setBoolean(null, true) }
            }
        }

        registerNativeAsyncMethod("hieuxyz.displayNameFonts.getStatus") {
            mapOf(
                "fonts" to DISPLAY_NAME_FONTS.map { buildFontStatusMap(it, overrideDir, officialFontDir, fontDir) },
                "fontPackVersion" to FONTPACK_VERSION,
                "fontsReadyFieldFound" to (fontsReadyField != null),
                "hookActive" to hookActive,
            )
        }

        registerNativeAsyncMethod("hieuxyz.displayNameFonts.retryFont") { rawArgs ->
            val args = rawArgs.asDelegate()
            val fileName: String by args.string()
            val entry = FONT_BY_NAME[fileName]
                ?: return@registerNativeAsyncMethod mapOf("ok" to false, "error" to "Unknown font: $fileName")
            val ok = downloadAndNormalizeFont(entry, fontDir)
            if (ok) {
                val allDownloaded = DISPLAY_NAME_FONTS.all {
                    hasValidFontHeader(File(officialFontDir, it.fileName)) || hasValidFontHeader(File(fontDir, it.fileName))
                }
                if (allDownloaded) {
                    runCatching { versionFile.writeText(FONTPACK_VERSION) }
                }
                syncFontsReadyField()
            }
            mapOf(
                "ok" to ok,
                "error" to if (ok) null else "Failed to download $fileName",
                "font" to buildFontStatusMap(entry, overrideDir, officialFontDir, fontDir),
            )
        }

        registerNativeAsyncMethod("hieuxyz.displayNameFonts.retryAll") { rawArgs ->
            val force = rawArgs.getOrNull(0) as? Boolean ?: false
            var failures = 0
            for (entry in DISPLAY_NAME_FONTS) {
                val hasOfficial = hasValidFontHeader(File(officialFontDir, entry.fileName))
                val hasDownloaded = hasValidFontHeader(File(fontDir, entry.fileName)) &&
                    isFontMetricsNormalized(File(fontDir, entry.fileName), entry.metrics)
                if (!force && (hasOfficial || hasDownloaded)) continue
                if (!downloadAndNormalizeFont(entry, fontDir)) {
                    failures += 1
                }
            }
            val count = DISPLAY_NAME_FONTS.count {
                resolveDisplayNameFontFile(overrideDir, officialFontDir, fontDir, it.fileName) != null
            }
            if (count == DISPLAY_NAME_FONTS.size) {
                runCatching { versionFile.writeText(FONTPACK_VERSION) }
            }
            syncFontsReadyField()
            mapOf(
                "ok" to (failures == 0),
                "count" to count,
                "total" to DISPLAY_NAME_FONTS.size,
                "failed" to failures,
                "fonts" to DISPLAY_NAME_FONTS.map { buildFontStatusMap(it, overrideDir, officialFontDir, fontDir) },
            )
        }

        registerNativeAsyncMethod("hieuxyz.displayNameFonts.saveOverrideBase64") { rawArgs ->
            val args = rawArgs.asDelegate()
            val fileName: String by args.string()
            val base64: String by args.string()
            val entry = FONT_BY_NAME[fileName]
                ?: return@registerNativeAsyncMethod mapOf("ok" to false, "error" to "Unknown font: $fileName")
            val tmp = File(overrideDir, "${entry.fileName}.tmp")
            val target = File(overrideDir, entry.fileName)
            var ok = false
            var errorMessage: String? = null
            runCatching {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                tmp.writeBytes(bytes)
                if (!hasValidFontHeader(tmp)) {
                    tmp.delete()
                    errorMessage = "Invalid font file (expected .ttf, .otf, or .ttc)"
                } else {
                    if (target.exists()) target.delete()
                    ok = tmp.renameTo(target)
                    if (!ok) {
                        tmp.copyTo(target, overwrite = true)
                        tmp.delete()
                        ok = hasValidFontHeader(target)
                    }
                }
            }.onFailure { err ->
                tmp.delete()
                errorMessage = err.message ?: "Failed to save font"
            }

            if (ok) {
                syncFontsReadyField()
            }
            mapOf(
                "ok" to ok,
                "error" to errorMessage,
                "font" to buildFontStatusMap(entry, overrideDir, officialFontDir, fontDir),
            )
        }

        registerNativeAsyncMethod("hieuxyz.displayNameFonts.removeOverride") { rawArgs ->
            val args = rawArgs.asDelegate()
            val fileName: String by args.string()
            val entry = FONT_BY_NAME[fileName]
                ?: return@registerNativeAsyncMethod mapOf("ok" to false, "error" to "Unknown font: $fileName")
            val target = File(overrideDir, entry.fileName)
            val deleted = !target.exists() || target.delete()
            mapOf(
                "ok" to deleted,
                "font" to buildFontStatusMap(entry, overrideDir, officialFontDir, fontDir),
            )
        }

        val resolveFontFile = dexFinder.findMethod {
            matcher {
                declaredClass {
                    usingEqStrings("Sakura-Normal", "Jellybean-Normal", "fonts/")
                }
                paramTypes(String::class.java.name, Boolean::class.javaPrimitiveType!!.name)
                returnType(File::class.java.name)
            }
        }

        val resolveReactTypeface = dexFinder.findMethod {
            matcher {
                modifiers(Modifier.STATIC)
                paramTypes(
                    String::class.java.name,
                    Int::class.javaPrimitiveType!!.name,
                    AssetManager::class.java.name,
                )
                returnType(Typeface::class.java.name)
                usingEqStrings("BoldBold", "ItalicItalic", "fonts/")
            }
        }

        val resolvePackAssetFile = resolveReactTypeface?.let { caller ->
            dexFinder.findMethod {
                matcher {
                    modifiers(Modifier.STATIC)
                    paramTypes(String::class.java.name)
                    returnType(File::class.java.name)
                    addCaller(DexMethod(caller).serialize())
                }
            }
        }

        fontsReadyField = resolvePackAssetFile?.declaringClass?.let { cls ->
            dexFinder.findField {
                matcher {
                    declaredClass(cls.name)
                    type(Boolean::class.javaPrimitiveType!!)
                    addReadMethod {
                        declaredClass("com.discord.on_demand_resource.OnDemandResourceModule")
                        name("hasOnDemandResource")
                    }
                }
            }
        }

        if (resolveFontFile == null && resolvePackAssetFile == null) return@start

        previousReady = runCatching { fontsReadyField?.getBoolean(null) }.getOrDefault(false) == true

        val versionMatches = runCatching { versionFile.readText().trim() == FONTPACK_VERSION }.getOrDefault(false)
        val missingEntries = DISPLAY_NAME_FONTS.filter { entry ->
            if (hasValidFontHeader(File(overrideDir, entry.fileName))) return@filter false
            if (hasValidFontHeader(File(officialFontDir, entry.fileName))) return@filter false
            !(versionMatches && hasValidFontHeader(File(fontDir, entry.fileName)) && isFontMetricsNormalized(File(fontDir, entry.fileName), entry.metrics))
        }

        if (missingEntries.isEmpty()) {
            syncFontsReadyField()
        } else {
            showFontToast("Downloading Display Name fonts (${missingEntries.size})...")
            downloadThread = Thread({
                var failures = 0
                for (entry in missingEntries) {
                    if (Thread.currentThread().isInterrupted) return@Thread
                    if (!downloadAndNormalizeFont(entry, fontDir)) {
                        failures += 1
                    }
                }
                val count = DISPLAY_NAME_FONTS.count {
                    resolveDisplayNameFontFile(overrideDir, officialFontDir, fontDir, it.fileName) != null
                }
                if (count == DISPLAY_NAME_FONTS.size) {
                    runCatching { versionFile.writeText(FONTPACK_VERSION) }
                }
                syncFontsReadyField()
                if (failures == 0 && count == DISPLAY_NAME_FONTS.size) {
                    showFontToast("Display Name fonts ready ($count/${DISPLAY_NAME_FONTS.size})")
                } else {
                    showFontToast("Display Name fonts: $count/${DISPLAY_NAME_FONTS.size} ready ($failures failed)")
                }
            }, "ValencedDisplayNameFonts").apply { start() }
        }

        val hook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val name = param.args[0] as? String ?: return
                resolveDisplayNameFontFile(overrideDir, officialFontDir, fontDir, name)?.let {
                    param.result = it
                }
            }
        }

        resolveFontFile?.let {
            unhooks += XposedBridge.hookMethod(it, hook)
            hookActive = true
        }
        resolvePackAssetFile?.let {
            unhooks += XposedBridge.hookMethod(it, hook)
            hookActive = true
        }
    }

    stop {
        downloadThread?.interrupt()
        downloadThread = null
        unhooks.forEach { it.unhook() }
        unhooks.clear()
        hookActive = false
        runCatching { fontsReadyField?.setBoolean(null, previousReady) }
        fontsReadyField = null
        requireReload()
    }
}
