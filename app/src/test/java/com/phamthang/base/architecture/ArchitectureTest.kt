package com.phamthang.base.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ArchitectureTest {

    private val mainSrc: File
        get() = File("src/main/java/com/phamthang/base").also {
            assertTrue("Source directory not found: ${it.absolutePath}", it.isDirectory)
        }

    private fun kotlinFiles(): List<File> =
        mainSrc.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sortedBy { it.path }
            .toList()

    private fun relativePath(file: File): String =
        file.relativeTo(mainSrc).invariantSeparatorsPath

    private fun findForbiddenImports(
        directoryPrefix: String,
        forbiddenPrefixes: List<String>
    ): List<String> = buildList {
        for (file in kotlinFiles()) {
            val relPath = relativePath(file)
            if (!relPath.startsWith(directoryPrefix)) continue
            val stripped = stripCommentsAndLiterals(file.readText())
            stripped.lines().forEachIndexed { index, line ->
                val target = parseImportTarget(line) ?: return@forEachIndexed
                if (forbiddenPrefixes.any { target.startsWith(it) }) {
                    add("$relPath:${index + 1}: import $target")
                }
            }
        }
    }

    private fun parseImportTarget(line: String): String? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("import ")) return null
        val rest = trimmed.removePrefix("import ").trimStart()
        return rest.takeWhile { !it.isWhitespace() && it != ';' }
            .takeIf { it.isNotEmpty() }
    }

    @Test
    fun `domain layer stays pure Kotlin`() {
        val violations = findForbiddenImports(
            directoryPrefix = "domain/",
            forbiddenPrefixes = listOf(
                "android.",
                "androidx.",
                "dagger.",
                "com.phamthang.base.core.",
                "com.phamthang.base.data.",
                "com.phamthang.base.presentation."
            )
        )
        assertTrue(
            "domain/ must not import framework or outer layers:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun `core layer does not know screens, and only core di knows data`() {
        val violations = findForbiddenImports(
            directoryPrefix = "core/",
            forbiddenPrefixes = listOf("com.phamthang.base.presentation.")
        ) + findForbiddenImports(
            directoryPrefix = "core/",
            forbiddenPrefixes = listOf("com.phamthang.base.data.")
        ).filterNot { it.startsWith("core/di/") }
        assertTrue(
            "core/ must not import presentation/, nor data/ outside core/di:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun `presentation layer does not depend on data`() {
        val violations = findForbiddenImports(
            directoryPrefix = "presentation/",
            forbiddenPrefixes = listOf("com.phamthang.base.data.")
        )
        assertTrue(
            "presentation/ must not import data/:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun `data layer depends only on domain`() {
        val violations = findForbiddenImports(
            directoryPrefix = "data/",
            forbiddenPrefixes = listOf(
                "com.phamthang.base.presentation.",
                "com.phamthang.base.core."
            )
        )
        assertTrue(
            "data/ must not import presentation/ or core/:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun `source files do not import banned reactive APIs`() {
        val bannedPrefixes = listOf(
            "androidx.lifecycle.LiveData",
            "androidx.lifecycle.MutableLiveData",
            "org.greenrobot.eventbus."
        )
        val violations = buildList {
            for (file in kotlinFiles()) {
                val relPath = relativePath(file)
                val stripped = stripCommentsAndLiterals(file.readText())
                stripped.lines().forEachIndexed { index, line ->
                    val target = parseImportTarget(line) ?: return@forEachIndexed
                    if (bannedPrefixes.any { target.startsWith(it) }) {
                        add("$relPath:${index + 1}: import $target")
                    }
                }
            }
        }
        assertTrue(
            "Banned reactive imports found:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun `source files contain no non-null assertions`() {
        val violations = buildList {
            for (file in kotlinFiles()) {
                val relPath = relativePath(file)
                val stripped = stripCommentsAndLiterals(file.readText())
                stripped.lines().forEachIndexed { index, line ->
                    if (line.contains("!!")) {
                        add("$relPath:${index + 1}: ${line.trim()}")
                    }
                }
            }
        }
        assertTrue(
            "Non-null assertions (!!) found:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun `source tree contains only Kotlin files`() {
        val javaFiles = mainSrc.walkTopDown()
            .filter { it.isFile && it.extension.equals("java", ignoreCase = true) }
            .map(::relativePath)
            .sorted()
            .toList()
        assertTrue(
            "Java files found under src/main/java/com/phamthang/base:\n${javaFiles.joinToString("\n")}",
            javaFiles.isEmpty()
        )
    }

    private fun stripCommentsAndLiterals(source: String): String {
        val out = StringBuilder(source.length)
        var i = 0
        val n = source.length
        while (i < n) {
            when {
                source.startsWith("//", i) -> {
                    out.append("  ")
                    i += 2
                    while (i < n && source[i] != '\n') {
                        out.append(' ')
                        i++
                    }
                }

                source.startsWith("/*", i) -> {
                    var depth = 1
                    out.append("  ")
                    i += 2
                    while (i < n && depth > 0) {
                        when {
                            source.startsWith("/*", i) -> {
                                depth++
                                out.append("  ")
                                i += 2
                            }

                            source.startsWith("*/", i) -> {
                                depth--
                                out.append("  ")
                                i += 2
                            }

                            source[i] == '\n' -> {
                                out.append('\n')
                                i++
                            }

                            else -> {
                                out.append(' ')
                                i++
                            }
                        }
                    }
                }

                source.startsWith("\"\"\"", i) -> {
                    out.append("   ")
                    i += 3
                    while (i < n) {
                        when {
                            source.startsWith("\"\"\"", i) && (i + 3 >= n || source[i + 3] != '"') -> {
                                out.append("   ")
                                i += 3
                                break
                            }

                            source[i] == '\n' -> {
                                out.append('\n')
                                i++
                            }

                            else -> {
                                out.append(' ')
                                i++
                            }
                        }
                    }
                }

                source[i] == '"' -> {
                    out.append(' ')
                    i++
                    while (i < n) {
                        val c = source[i]
                        when {
                            c == '\\' && i + 1 < n -> {
                                out.append(' ')
                                out.append(if (source[i + 1] == '\n') '\n' else ' ')
                                i += 2
                            }

                            c == '"' -> {
                                out.append(' ')
                                i++
                                break
                            }

                            c == '\n' -> {
                                out.append('\n')
                                i++
                            }

                            else -> {
                                out.append(' ')
                                i++
                            }
                        }
                    }
                }

                source[i] == '\'' -> {
                    out.append(' ')
                    i++
                    while (i < n) {
                        val c = source[i]
                        when {
                            c == '\\' && i + 1 < n -> {
                                out.append(' ')
                                out.append(if (source[i + 1] == '\n') '\n' else ' ')
                                i += 2
                            }

                            c == '\'' -> {
                                out.append(' ')
                                i++
                                break
                            }

                            c == '\n' -> {
                                out.append('\n')
                                i++
                            }

                            else -> {
                                out.append(' ')
                                i++
                            }
                        }
                    }
                }

                else -> {
                    out.append(source[i])
                    i++
                }
            }
        }
        return out.toString()
    }
}
