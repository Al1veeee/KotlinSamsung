import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.security.MessageDigest
import kotlin.system.measureTimeMillis

fun main(args: Array<String>) = runBlocking {
    // TIP: Use System.getProperty("user.home") to make it work on any user
    // Or correct "alide" to "Al1veeee"
    val projectDir = System.getProperty("user.dir") // Gets the current project directory usually
    val jsonPath = "$projectDir\\src\\main\\resources"

    // Alternatively, hardcode the correct user:
    // val jsonPath = "C:\\Users\\Al1veeee\\IdeaProjects\\Task4.2\\src\\main\\resources"

    val timeoutSeconds = 10L

    try {
        val time = measureTimeMillis {
            val result = withTimeoutOrNull(timeoutSeconds * 1000) {
                findDuplicates(jsonPath)
            }

            if (result == null) {
                println("The search was cancelled due to a timeout")
            } else {
                printDuplicates(result)
            }
        }
        println("Execution Time: ${time / 1000.0} sec.") // Use double for better precision

    } catch (e: Exception) {
        // This catches the "Directory is not found" or any file access errors
        println("Error occurred: ${e.message}")
    }
}

suspend fun findDuplicates(jsonPath: String): Map<String, List<File>> = coroutineScope {
    val rootDir = File(jsonPath)

    if (!rootDir.exists() || !rootDir.isDirectory) {
        throw IllegalArgumentException("Directory is not found: $jsonPath")
    }

    val jsonFiles = rootDir.walkTopDown()
        .filter { it.isFile && it.extension.lowercase() == "json" }
        .toList()

    if (jsonFiles.isEmpty()) {
        println("No JSON files found in directory.")
        return@coroutineScope emptyMap()
    }

    val deferredHashes = jsonFiles.map { file ->
        async(Dispatchers.IO) {
            val hash = computeSha256(file)
            hash to file
        }
    }

    deferredHashes.awaitAll()
        .groupBy({ it.first }, { it.second })
        .filter { it.value.size > 1 }
}

suspend fun computeSha256(file: File): String = withContext(Dispatchers.IO) {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(8192)
        var bytesRead: Int
        while (input.read(buffer).also { bytesRead = it } != -1) {
            ensureActive()
            digest.update(buffer, 0, bytesRead)
        }
    }
    digest.digest().joinToString("") { "%02x".format(it) }
}

fun printDuplicates(duplicates: Map<String, List<File>>) {
    if (duplicates.isEmpty()) {
        println("No duplicates found.")
        return
    }

    println("Found ${duplicates.size} groups of duplicates:\n")
    duplicates.forEach { (hash, files) ->
        println("SHA-256: $hash")
        files.forEach { println("   ${it.absolutePath}") }
        println()
    }
}