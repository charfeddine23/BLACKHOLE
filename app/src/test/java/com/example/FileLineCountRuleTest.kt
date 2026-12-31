package com.example

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class FileLineCountRuleTest {

    @Test
    fun noKotlinSourceFileExceeds800Lines() {
        val maxLines = 800
        val srcRoot = listOf(File("src"), File("app/src")).firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src directory from working dir: ${File(".").absolutePath}")

        val offenders = srcRoot
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .map { file -> file to file.useLines { it.count() } }
            .filter { (_, count) -> count > maxLines }
            .sortedByDescending { it.second }
            .toList()

        assertTrue(
            buildString {
                appendLine("Files exceeding $maxLines-line limit:")
                offenders.forEach { (file, count) ->
                    appendLine("  - ${file.path}: $count lines")
                }
            },
            offenders.isEmpty(),
        )
    }
}
