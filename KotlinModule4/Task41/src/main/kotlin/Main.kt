import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.charset.Charset
import kotlin.random.Random
import kotlin.system.measureTimeMillis


@Serializable
data class User(
    val id: Int,
    val name: String
)

@Serializable
data class SalesItem(
    val product: String,
    val qty: Int,
    val revenue: Int
)

@Serializable
data class SalesData(
    val today: String,
    val items: List<SalesItem>
)

@Serializable
data class WeatherData(
    val city: String,
    val temp: Int,
    val condition: String
)
//---

fun readTextResource(name: String): String {
    return object {}.javaClass.getResource("/$name")
        ?.readText(Charsets.UTF_8)
        ?: error("Ресурс не найден: $name")
}

//---

fun randFail(name: String) {
    if (Random.nextDouble() < 0.4)
        throw RuntimeException("Произошла случайная ошибка в задаче '$name'!")
    }

//---
suspend fun loadUsers(): List<String> {
    delay(1800)
    randFail("Загрузка пользователей")
    val usersJson = readTextResource("users.json")
    val users = Json.decodeFromString<List<User>>(usersJson)
    return users.map { it.name }
}

suspend fun loadSalesOfDay(): Map<String, Int> {
    delay(1200)
    randFail("Загрузка продаж")
    val salesJson = readTextResource("sales.json")
    val sales = Json.decodeFromString<SalesData>(salesJson)
    return sales.items.associate { it.product to it.qty }
}

suspend fun loadWeather(): List<String> {
    delay(2500)
    randFail("Загрузка погоды")
    val weatherJson = readTextResource("weather.json")
    val weatherList = Json.decodeFromString<List<WeatherData>>(weatherJson)
    return weatherList.map { "${it.city}: ${it.temp}°C" }
}

        fun main() = runBlocking {
            val time = measureTimeMillis {

                    val usersDeferred = async {
                        try {
                            loadUsers()
                        } catch (e: Exception) {
                            println("[Ошибка] Не удалось загрузить пользователя: ${e.message}")
                            null
                        }
                    }

                    val salesDeffered = async {
                        try {
                            loadSalesOfDay()
                        } catch (e: Exception) {
                            println("[Ошибка] Не удалось загрузить продажи за день: ${e.message}")
                            null
                        }
                    }

                    val weatherDeffered = async {
                        try {
                            loadWeather()
                        } catch (e: Exception) {
                            println("[Ошибка] Не удалось загрузить погоду: ${e.message}")
                            null
                        }
                    }

                    val users = usersDeferred.await()
                    val sales = salesDeffered.await()
                    val weather = weatherDeffered.await()

                    println("\nРезультаты:")

                    if (users != null)
                        println("Пользователи: $users")
                    else
                        println("Пользователи: [Ошибка] Задача не выполнена.")

                    if (sales != null)
                        println("Продажи: $sales")
                    else
                        println("Продажи: [Ошибка] Задача не выполнена.")

                    if (weather != null)
                        println("Погода: $weather")
                    else
                        println("Погода: [Ошибка] Задача не выполнена.")
                }
                println("\nВремя выполнения: ${time/1000.0} сек")
            }