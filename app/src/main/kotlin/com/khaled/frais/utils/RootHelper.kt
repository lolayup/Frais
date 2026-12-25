package com.khaled.frais.utils

import java.io.DataOutputStream

object RootHelper {
    private var cachedRootAvailable: Boolean? = null

    fun isRootAvailable(): Boolean {
        cachedRootAvailable?.let { return it }
        val available = runCatching {
            val process = Runtime.getRuntime().exec("su -c id")
            val exitCode = process.waitFor()
            exitCode == 0
        }.getOrDefault(false)
        cachedRootAvailable = available
        return available
    }

    fun execute(command: String): Pair<Int, String> {
        return runCatching {
            val process = Runtime.getRuntime().exec("su")
            val outputStream = DataOutputStream(process.outputStream)
            outputStream.writeBytes("$command\n")
            outputStream.writeBytes("exit\n")
            outputStream.flush()
            outputStream.close()

            val exitCode = process.waitFor()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val error = process.errorStream.bufferedReader().use { it.readText() }
            exitCode to (output.ifBlank { error })
        }.getOrElse {
            HLog.e(it)
            -1 to (it.localizedMessage ?: "Root execution failed")
        }
    }
}
