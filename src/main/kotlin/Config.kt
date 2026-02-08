package org.example

import java.io.File

data class ServerConfig(
    val port: Int = 8080,
    val host: String = "0.0.0.0",
    val username: String = "dev",
    val password: String = "pass"
)

fun loadConfig(): ServerConfig {
    val configFile = File(System.getProperty("user.home"), ".todo-server.conf")

    if (!configFile.exists()) {
        println("Config file not found at ${configFile.absolutePath}, creating default config")
        createDefaultConfig(configFile)
    }

    val properties = mutableMapOf<String, String>()

    try {
        configFile.forEachLine { line ->
            val trimmed = line.trim()
            // Skip empty lines and comments
            if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                val parts = trimmed.split("=", limit = 2)
                if (parts.size == 2) {
                    properties[parts[0].trim()] = parts[1].trim()
                }
            }
        }
    } catch (e: Exception) {
        println("Error reading config file: ${e.message}")
        return ServerConfig()
    }

    return ServerConfig(
        port = properties["port"]?.toIntOrNull() ?: 8080,
        host = properties["host"] ?: "0.0.0.0",
        username = properties["username"] ?: "dev",
        password = properties["password"] ?: "pass"
    )
}

fun createDefaultConfig(configFile: File) {
    try {
        val defaultConfig = """# Todo Server Configuration
# Port to listen on
port=8080

# Host to bind to
host=0.0.0.0

# Username for basic auth
username=dev

# Password for basic auth
password=pass
"""
        configFile.writeText(defaultConfig)
        println("Default config file created at ${configFile.absolutePath}")
    } catch (e: Exception) {
        println("Error creating default config file: ${e.message}")
    }
}

