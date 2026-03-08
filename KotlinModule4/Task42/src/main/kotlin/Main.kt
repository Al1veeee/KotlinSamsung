import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.security.MessageDigest
import kotlin.system.measureTimeMillis
import kotlin.time.measureTime

fun main(args: Array<String>) = runBlocking {
    val JsonPath = "C:\\Users\\alide\\IdeaProjects\\Task4.2\\src\\main\\resources" // Создаём путь до директории
    val timeoutSeconds = 10L // 10 секунд

    val time = measureTimeMillis {

        // Таймаут всей операции
        // result / null
        val result = withTimeoutOrNull(timeoutSeconds * 1000) {
            findDuplicates(JsonPath)
        }

        if (result == null) {
            println("The search was cancelled due to a timeout")
        } else {
            printDuplicates(result)
        }
    }

    println("Execution Time: ${time / 1000} sec.")
}

suspend fun findDuplicates(JsonPath: String): Map<String, List<File>> = coroutineScope { // Хэш + Список файлов дубликатов

    // Указываем путь файлу к директории
    val rootDir = File(JsonPath)

    // Проверка наличия директории
    if (!rootDir.exists() || !rootDir.isDirectory) {
        throw IllegalArgumentException("Directory is not found")
    }

    // Рекурсивный обход всех вложенных папок
    val jsonFiles = rootDir.walkTopDown()
        .filter { it.isFile && it.extension.lowercase() == "json" }
        .toList()

    val deferredHashes = jsonFiles.map { file ->
        async (Dispatchers.IO) {
            val hash = computeSha256(file)
            hash to file
        }
    }

    val hashResults = deferredHashes.awaitAll()

    // Группировка по хэшу
    hashResults
        .groupBy({ it.first }, { it.second })
        .filter { it.value.size > 1 } // только дубликаты
}

suspend fun computeSha256(file: File): String = withContext(Dispatchers.IO) {

    val digest = MessageDigest.getInstance("SHA-256") // Перевод в численное представление 64 hex

    file.inputStream().use { input ->
        val buffer = ByteArray(8192) // 8 кб буфер примерно для 100 файлов
        var bytesRead: Int

        while (input.read(buffer).also { bytesRead = it } != -1) {
            ensureActive() // проверка отмены
            digest.update(buffer, 0, bytesRead)
        }
    }

    digest.digest().joinToString("") { "%02x".format(it) }
}

fun printDuplicates(duplicates: Map<String, List<File>>) {

    if (duplicates.isEmpty()) {
        println("Duplicates is not found")
        return
    }

    println("Group of duplicates is found:\n")

    duplicates.forEach { (hash, files) ->
        println("SHA-256: $hash")
        files.forEach { println("   ${it.absolutePath}") }
        println()
    }
}