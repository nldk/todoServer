package org.example

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.UserIdPrincipal
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.basic
import io.ktor.server.auth.principal
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.concurrent.thread

@Serializable
data class TodoFile(val name: String,val todos: MutableList<Todo>)
@Serializable
data class Todo(val id: Int, var text: String, var done: Boolean = false)

fun main() {
    var nextid = 0

    // Initialize persistence
    val persistence = TodoPersistence()
    val todoFile = persistence.loadTodos()

    // Update nextid to be higher than any existing todo id
    nextid = (todoFile.todos.maxOfOrNull { it.id } ?: -1) + 1

    // Load configuration from ~/.todo-server.conf file
    val config = loadConfig()
    val port: Int = config.port
    val host: String = config.host
    val username: String = config.username
    val password: String = config.password

    println("Starting server on $host:$port")

    // Start auto-save thread
    persistence.startAutoSave(todoFile)

    // Add shutdown hook to save on exit
    Runtime.getRuntime().addShutdownHook(thread(start = false) {
        println("Shutting down server...")
        persistence.stopAutoSave(todoFile)
    })

    embeddedServer(Netty, port = port, host = host) {
        install(Authentication){
            basic("basic-auth") {
                realm = "Todo Server"
                validate { credentials ->
                    if (credentials.name == username && credentials.password == password) {
                        UserIdPrincipal(credentials.name)
                    }else{
                        println("unauthorized user ${credentials.name} (${credentials.password})")
                        null
                    }
                }
            }
        }
        routing {
            authenticate("basic-auth") {
                post("/AddTodo") {
                    if (call.principal<UserIdPrincipal>() != null) {
                        val todo = call.receiveText()
                        todoFile.todos.add(Todo(nextid,todo))
                        nextid++
                        call.respond(HttpStatusCode.OK)
                    } else {
                        println("unauthorized ${call.principal<UserIdPrincipal>()}")
                        call.respond(HttpStatusCode.Unauthorized)
                    }
                }
                post("/DeleteTodo") {
                    if (call.principal<UserIdPrincipal>() != null) {
                        val todo: Todo = Json.decodeFromString<Todo>(call.receiveText()) ?: return@post
                        val index = todoFile.todos.indexOfFirst { it.id == todo.id }
                        if (index == -1) {
                            return@post
                        }
                        todoFile.todos.removeAt(index)
                    } else {
                        call.respond(HttpStatusCode.Unauthorized)
                    }
                }
                post("/TodoDone") {
                    if (call.principal<UserIdPrincipal>() != null) {
                        val todo: Todo = Json.decodeFromString<Todo>(call.receiveText()) ?: return@post
                        val localTodo = todoFile.todos.find { it.id == todo.id } ?: return@post
                        localTodo.done = true
                    } else {
                        call.respond(HttpStatusCode.Unauthorized)
                    }
                }
                post("/TodoUndone") {
                    if (call.principal<UserIdPrincipal>() != null) {
                        val todo: Todo = Json.decodeFromString<Todo>(call.receiveText()) ?: return@post
                        val localTodo = todoFile.todos.find { it.id == todo.id } ?: return@post
                        localTodo.done = false
                    } else {
                        call.respond(HttpStatusCode.Unauthorized)
                    }
                }
                post("/UpdateTodo") {
                    if (call.principal<UserIdPrincipal>() != null) {
                        val todo: Todo = Json.decodeFromString<Todo>(call.receiveText()) ?: return@post
                        val localTodo = todoFile.todos.find { it.id == todo.id } ?: return@post
                        localTodo.done = todo.done
                        localTodo.text = todo.text
                    } else {
                        call.respond(HttpStatusCode.Unauthorized)
                    }
                }
                get("/getTodos") {
                    if (call.principal<UserIdPrincipal>() != null) {
                        if (todoFile.todos.isEmpty()) {
                            call.respondText("No todos found", status = HttpStatusCode.NotFound)
                        }
                        call.respondText(Json.encodeToString(todoFile));
                    } else {
                        call.respond(HttpStatusCode.Unauthorized)
                    }
                }
                get("/getTodoWithId") {
                    if (call.principal<UserIdPrincipal>() != null) {
                        val todo = todoFile.todos.find { it.id == call.receiveText().toInt() }?:return@get
                        call.respondText(Json.encodeToString(todo), status = HttpStatusCode.OK)
                    } else {
                        call.respond(HttpStatusCode.Unauthorized)
                    }
                }
            }
        }
    }.start(wait = true)
}