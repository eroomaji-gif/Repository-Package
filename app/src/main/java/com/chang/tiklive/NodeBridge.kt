package com.chang.tiklive

import android.content.Context
import android.content.res.AssetManager
import android.system.Os
import java.io.File
import java.io.FileNotFoundException

/**
 * รัน Node.js (nodejs-mobile) ในแอป เพื่อเปิด server.mjs เดิมที่ 127.0.0.1:PORT
 * Node เริ่มได้ครั้งเดียวต่อโปรเซส ถ้ามันหยุดต้องปิดแอปแล้วเปิดใหม่
 */
object NodeBridge {
    const val PORT = 3917
    private const val ASSET_DIR = "nodejs-project"

    @Volatile
    private var started = false

    @Suppress("FunctionName")
    external fun startNode(args: Array<String>): Int

    @Synchronized
    fun start(ctx: Context, onProblem: (String) -> Unit) {
        if (started) return
        started = true
        val app = ctx.applicationContext
        Thread(null, {
            try {
                val dir = File(app.filesDir, ASSET_DIR)
                extractIfNeeded(app, dir)
                Os.setenv("HOME", app.filesDir.path, true)
                Os.setenv("TMPDIR", app.cacheDir.path, true)
                System.loadLibrary("node")
                System.loadLibrary("nodebridge")
                val rc = startNode(arrayOf("node", File(dir, "main.mjs").path))
                onProblem("เซิร์ฟเวอร์ในแอปหยุดทำงาน (รหัส $rc) ปิดแอปแล้วเปิดใหม่")
            } catch (e: UnsatisfiedLinkError) {
                onProblem("แอปนี้ build มาโดยไม่มี Node ในตัว (ยังไม่ได้รัน setup.mjs) ดู README.md")
            } catch (e: Exception) {
                onProblem("เริ่มเซิร์ฟเวอร์ในแอปไม่ได้: ${e.message}")
            }
        }, "node", 4L * 1024 * 1024).start()
    }

    private fun extractIfNeeded(ctx: Context, dir: File) {
        val stamp = ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime.toString()
        val marker = File(dir, ".stamp")
        if (File(dir, "main.mjs").exists() && marker.exists() && marker.readText() == stamp) return
        if (ctx.assets.list(ASSET_DIR).isNullOrEmpty()) {
            throw IllegalStateException("ไม่พบโฟลเดอร์ $ASSET_DIR ใน assets (ยังไม่ได้รัน setup.mjs)")
        }
        dir.deleteRecursively()
        copyAssets(ctx.assets, ASSET_DIR, dir)
        marker.writeText(stamp)
    }

    private fun copyAssets(am: AssetManager, path: String, dest: File) {
        val children = am.list(path) ?: emptyArray()
        if (children.isEmpty()) {
            try {
                am.open(path).use { input ->
                    dest.parentFile?.mkdirs()
                    dest.outputStream().use { input.copyTo(it) }
                }
            } catch (e: FileNotFoundException) {
                dest.mkdirs() // โฟลเดอร์ว่าง
            }
        } else {
            dest.mkdirs()
            children.forEach { copyAssets(am, "$path/$it", File(dest, it)) }
        }
    }
}
