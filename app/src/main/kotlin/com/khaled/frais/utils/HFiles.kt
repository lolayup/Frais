package com.khaled.frais.utils

import android.os.FileUtils
import android.system.Os
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.*
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.io.path.exists
import kotlin.io.copyTo as ktCopyTo

object HFiles {
    fun exists(path: String): Boolean = when {
        HTarget.O -> Files.exists(Paths.get(path))
        else -> File(path).exists()
    }

    fun createDirectories(dir: String): Boolean = when {
        HTarget.O -> Files.createDirectories(Paths.get(dir)).exists()
        else -> File(dir).mkdirs()
    }

    suspend fun copy(source: InputStream, target: OutputStream) = withContext(Dispatchers.IO) {
        if (HTarget.Q) {
            FileUtils.copy(source, target)
        } else if (source is FileInputStream && target is FileOutputStream) {
            copy(source, target)
        } else {
            source.ktCopyTo(target)
        }
    }

    private suspend fun copy(source: FileInputStream, target: FileOutputStream) = withContext(Dispatchers.IO) {
        if (HTarget.Q) {
            FileUtils.copy(source.fd, target.fd)
        } else {
            source.channel.use {
                target.channel.use { outputChannel ->
                    copy(it, outputChannel)
                }
            }
        }
    }

    private suspend fun copy(source: FileChannel, out: FileChannel) = withContext(Dispatchers.IO) {
        val size = source.size()
        var left = size
        while (left > 0) {
            left -= source.transferTo(size - left, left, out)
        }
    }




    fun read(source: String): String? = runCatching {
        File(source).readText()
    }.getOrNull()

    fun write(target: String, text: String): Boolean {
        val targetFile = File(target)
        val parent = targetFile.absoluteFile.parentFile ?: return false

        if (!parent.isDirectory) return false

        val tempFile = File(
            parent,
            ".${targetFile.name}.${UUID.randomUUID()}.tmp"
        )

        return try {
            FileOutputStream(tempFile).use { output ->
                output.write(text.toByteArray(Charsets.UTF_8))
                output.flush()
                output.fd.sync()
            }

            Os.rename(tempFile.absolutePath, targetFile.absolutePath)
            true
        } catch (error: Exception) {
            tempFile.delete()
            false
        }
    }
}
