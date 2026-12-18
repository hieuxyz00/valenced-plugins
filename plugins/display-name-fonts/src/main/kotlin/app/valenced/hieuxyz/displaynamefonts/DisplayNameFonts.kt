@file:JvmName("DisplayNameFonts")

package app.valenced.hieuxyz.displaynamefonts

import android.content.res.AssetManager
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import app.valenced.plugins.plugin
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import org.luckypray.dexkit.wrap.DexMethod
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.net.HttpURLConnection
import java.net.URL

private const val FONTPACK_VERSION = "1"

private val DISPLAY_NAME_FONT_URLS = mapOf(
    "Sakura-Normal.ttf" to "https://fonts.gstatic.com/s/cherrybombone/v11/y83DW4od1h6KlV3c6JJhRhGOdhrKDA.ttf",
    "Jellybean-Normal.ttf" to "https://fonts.gstatic.com/s/chicle/v27/lJwG-pw9i2dqU-BDyQ.ttf",
    "Modern-Medium.ttf" to "https://fonts.gstatic.com/s/museomoderno/v29/zrf30HnU0_7wWdMrFcWqSEXPVyEaWJ55pTleMmREuew.ttf",
    "Medieval-Normal.ttf" to "https://www.typedump.com/fonts/Neo-castel.ttf",
    "8Bit-Normal.ttf" to "https://fonts.gstatic.com/s/pixelifysans/v3/CHy2V-3HFUT7aC4iv1TxGDR9DHEserHN25py2TTp0H1Y.ttf",
    "Vampyre-Normal.ttf" to "https://raw.githubusercontent.com/collletttivo/sinistre/main/fonts/Sinistre-Regular.ttf",
    "Tempo-SemiBold.ttf" to "https://fonts.gstatic.com/s/zillaslab/v12/dFa5ZfeM_74wlPZtksIFYuUe2HQ.ttf",
    "MonkeyBars-Bold.ttf" to "https://fonts.gstatic.com/s/playpensans/v22/dg43_pj1p6gXP0gzAZgm4c8XQArSU7ACQSn4IhNmunQ.ttf",
    "Mainframe-Bold.ttf" to "https://fonts.gstatic.com/s/orbitron/v35/yMJMMIlzdpvBhQQL_SC3X9yhF25-T1ny_Cmxpg.ttf",
    "Headbang-Normal.ttf" to "https://fonts.gstatic.com/s/newrocker/v17/MwQzbhjp3-HImzcCU_cJkGM.ttf",
    "Journal-Bold.ttf" to "https://fonts.gstatic.com/s/kalam/v18/YA9Qr0Wd4kDdMtDqHQLL.ttf",
    "Pricedown-Bold.ttf" to "https://raw.githubusercontent.com/alextwothousand/pricedown-font-web/master/pricedown.otf",
)

private val DISPLAY_NAME_FONT_BY_PREFIX = DISPLAY_NAME_FONT_URLS.keys.associateBy {
    it.substringBefore('-') + '-'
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

private fun resolveDisplayNameFontFile(fontDir: File, rawName: String): File? {
    val fileName = if (rawName.endsWith(".ttf")) rawName else "$rawName.ttf"
    val targetName = if (fileName in DISPLAY_NAME_FONT_URLS) {
        fileName
    } else {
        val dashIndex = fileName.indexOf('-')
        if (dashIndex <= 0) return null
        DISPLAY_NAME_FONT_BY_PREFIX[fileName.substring(0, dashIndex + 1)] ?: return null
    }
    val file = File(fontDir, targetName)
    return if (file.isFile && file.length() > 0L) file else null
}

@Suppress("UNUSED")
val displayNameFonts = plugin {
    val unhooks = mutableListOf<XC_MethodHook.Unhook>()
    var fontsReadyField: Field? = null
    var previousReady = false
    var downloadThread: Thread? = null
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
        val resolveFontFile = dexFinder.findClass {
            matcher { usingEqStrings("Sakura-Normal", "Jellybean-Normal", "fonts/") }
        }?.declaredMethods?.singleOrNull {
            it.returnType == File::class.java &&
                it.parameterTypes.size == 2 &&
                it.parameterTypes[0] == String::class.java &&
                it.parameterTypes[1] == Boolean::class.javaPrimitiveType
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

        val fontDir = File(storageDir, "fonts").apply { mkdirs() }
        val versionFile = File(fontDir, ".version")
        val versionMatches = runCatching { versionFile.readText().trim() == FONTPACK_VERSION }.getOrDefault(false)
        val allFontsReady = versionMatches && DISPLAY_NAME_FONT_URLS.keys.all {
            hasValidFontHeader(File(fontDir, it))
        }

        if (allFontsReady) {
            runCatching { fontsReadyField?.setBoolean(null, true) }
        } else {
            showFontToast("Downloading Display Name fonts...")
            downloadThread = Thread({
                var failures = 0
                for ((fileName, url) in DISPLAY_NAME_FONT_URLS) {
                    if (Thread.currentThread().isInterrupted) return@Thread
                    val target = File(fontDir, fileName)
                    if (versionMatches && hasValidFontHeader(target)) continue
                    val tmp = File(fontDir, "$fileName.tmp")
                    var ok = false
                    runCatching {
                        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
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
                                    ok = tmp.renameTo(target)
                                }
                            }
                            if (!ok) {
                                tmp.delete()
                            }
                        } finally {
                            conn.disconnect()
                        }
                    }.onFailure {
                        tmp.delete()
                        log.w("Failed to download display name font $fileName: ${it.message}")
                    }
                    if (!ok) {
                        failures += 1
                    }
                }
                val count = DISPLAY_NAME_FONT_URLS.keys.count { hasValidFontHeader(File(fontDir, it)) }
                if (count == DISPLAY_NAME_FONT_URLS.size) {
                    runCatching { versionFile.writeText(FONTPACK_VERSION) }
                }
                if (count > 0) {
                    runCatching { fontsReadyField?.setBoolean(null, true) }
                }
                if (failures == 0 && count == DISPLAY_NAME_FONT_URLS.size) {
                    showFontToast("Display Name fonts ready ($count/${DISPLAY_NAME_FONT_URLS.size})")
                } else {
                    showFontToast("Display Name fonts: $count/${DISPLAY_NAME_FONT_URLS.size} ready ($failures failed)")
                }
            }, "ValencedDisplayNameFonts").apply { start() }
        }

        val hook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val name = param.args[0] as? String ?: return
                resolveDisplayNameFontFile(fontDir, name)?.let { param.result = it }
            }
        }

        resolveFontFile?.let { unhooks += XposedBridge.hookMethod(it, hook) }
        resolvePackAssetFile?.let { unhooks += XposedBridge.hookMethod(it, hook) }
    }

    stop {
        downloadThread?.interrupt()
        downloadThread = null
        unhooks.forEach { it.unhook() }
        unhooks.clear()
        runCatching { fontsReadyField?.setBoolean(null, previousReady) }
        fontsReadyField = null
        requireReload()
    }
}
