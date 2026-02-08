package org.example

import kotlinx.serialization.json.Json
import java.io.File
import kotlin.concurrent.thread

class TodoPersistence {
    private val dataFile = File(System.getProperty("user.home"), ".todo-server.data")
    private var saveThread: Thread? = null
    private var shouldStop = false

    fun loadTodos(): TodoFile {
        return try {
            if (dataFile.exists()) {
                val content = dataFile.readText()
                Json.decodeFromString<TodoFile>(content)
            } else {
                println("No saved todos found at ${dataFile.absolutePath}")
                TodoFile("", mutableListOf())
            }
        } catch (e: Exception) {
            println("Error loading todos: ${e.message}")
            TodoFile("", mutableListOf())
        }
    }

    fun saveTodos(todoFile: TodoFile) {
        try {
            val jsonContent = Json.encodeToString(TodoFile.serializer(), todoFile)
            dataFile.writeText(jsonContent)
        } catch (e: Exception) {
            println("Error saving todos: ${e.message}")
        }
    }

    fun startAutoSave(todoFile: TodoFile, intervalSeconds: Long = 10) {
        shouldStop = false
        saveThread = thread(isDaemon = false) {
            while (!shouldStop) {
                try {
                    Thread.sleep(intervalSeconds * 1000)
                    if (!shouldStop) {
                        saveTodos(todoFile)
                        println("Auto-saved todos to ${dataFile.absolutePath}")
                    }
                } catch (e: InterruptedException) {
                    break
                } catch (e: Exception) {
                    println("Error in auto-save: ${e.message}")
                }
            }
        }
    }

    fun stopAutoSave(todoFile: TodoFile) {
        shouldStop = true
        // Final save before stopping
        saveTodos(todoFile)
        println("Final save completed at ${dataFile.absolutePath}")

        // Wait for the save thread to finish
        try {
            saveThread?.join(5000)
        } catch (e: Exception) {
            println("Error waiting for save thread: ${e.message}")
        }
    }
}

