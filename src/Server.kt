import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

class WebSocketClientHandle(val socket: Socket, val clientId: Int, val clients: CopyOnWriteArrayList<WebSocketClientHandle>) {
    private val reader = socket.getInputStream().bufferedReader()
    private val writer = socket.getOutputStream().bufferedWriter()
    private var running = true

    fun handle() {
        try {
            if (!performWebSocketHandshake()) {
                disconnect()
                return
            }

            println("Клиент $clientId подключен: ${socket.inetAddress.hostAddress}")
            sendWebSocketMessage("Добро пожаловать в чат! Ваш id: $clientId")
            broadcast("Клиент #$clientId присоединился к чату", this)

            while (running) {
                val frame = readWebSocketFrame() ?: break
                val message = String(frame.payload, Charsets.UTF_8)

                if (message == "/exit") {
                    break
                }
                println("Клиент #$clientId: $message")
                broadcast("Клиент #$clientId: $message", this)
            }
        } catch (e: Exception) {
            println("Ошибка с клиентом $clientId: ${e.message}")
        } finally {
            disconnect()
        }
    }

    private fun performWebSocketHandshake(): Boolean {
        val headers = mutableMapOf<String, String>()
        var line: String?

        while (reader.readLine().also { line = it } != null && line != "") {
            if (line!!.contains(":")) {
                val parts = line!!.split(":", limit = 2)
                headers[parts[0].trim()] = parts[1].trim()
            }
        }

        val webSocketKey = headers["Sec-WebSocket-Key"] ?: return false

        val magicString = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        val combined = webSocketKey + magicString
        val sha1 = MessageDigest.getInstance("SHA-1").digest(combined.toByteArray())
        val acceptKey = Base64.getEncoder().encodeToString(sha1)

        writer.write("HTTP/1.1 101 Switching Protocols\r\n")
        writer.write("Upgrade: websocket\r\n")
        writer.write("Connection: Upgrade\r\n")
        writer.write("Sec-WebSocket-Accept: $acceptKey\r\n")
        writer.write("\r\n")
        writer.flush()

        return true
    }

    private fun readWebSocketFrame(): WebSocketFrame? {
        val input = socket.getInputStream()

        val firstByte = input.read()
        if (firstByte == -1) return null

        val opcode = firstByte and 0x0F

        val secondByte = input.read()
        if (secondByte == -1) return null

        val masked = (secondByte and 0x80) != 0
        var payloadLength = secondByte and 0x7F

        if (payloadLength == 126) {
            val lengthBytes = ByteArray(2)
            if (input.read(lengthBytes) != 2) return null
            payloadLength = ((lengthBytes[0].toInt() and 0xFF) shl 8) or (lengthBytes[1].toInt() and 0xFF)
        } else if (payloadLength == 127) {
            val lengthBytes = ByteArray(8)
            input.read(lengthBytes)
            payloadLength = 0
        }

        val maskingKey = if (masked) {
            val key = ByteArray(4)
            if (input.read(key) != 4) return null
            key
        } else {
            null
        }

        val payload = ByteArray(payloadLength)
        if (input.read(payload) != payloadLength) return null
        if (masked && maskingKey != null) {
            for (i in payload.indices) {
                payload[i] = (payload[i].toInt() xor maskingKey[i % 4].toInt()).toByte()
            }
        }

        return WebSocketFrame(opcode, payloadLength, payload)
    }

    fun sendWebSocketMessage(message: String) {
        try {
            val payload = message.toByteArray(Charsets.UTF_8)
            val frame = buildWebSocketFrame(payload)
            socket.getOutputStream().write(frame)
            socket.getOutputStream().flush()
        } catch (e: Exception) {
            println("Ошибка отправки сообщения клиенту $clientId: ${e.message}")
        }
    }

    private fun buildWebSocketFrame(payload: ByteArray): ByteArray {
        val output = java.io.ByteArrayOutputStream()

        output.write(0x81)

        if (payload.size <= 125) {
            output.write(payload.size)
        } else if (payload.size <= 65535) {
            output.write(126)
            output.write((payload.size shr 8) and 0xFF)
            output.write(payload.size and 0xFF)
        } else {
            output.write(127)
            for (i in 0 until 8) {
                output.write((payload.size shr (56 - i * 8)) and 0xFF)
            }
        }


        output.write(payload)

        return output.toByteArray()
    }

    private fun broadcast(message: String, sender: WebSocketClientHandle?) {
        clients.forEach { client ->
            if (client != sender) {
                client.sendWebSocketMessage(message)
            }
        }
    }

    private fun disconnect() {
        running = false
        try {
            socket.close()
            clients.remove(this)
            println("Клиент #$clientId отключен")
            broadcast("Клиент #$clientId покинул чат", null)
        } catch (e: Exception) {
            println("Ошибка при закрытии соединения: ${e.message}")
        }
    }
}

data class WebSocketFrame(
    val opcode: Int,
    val payloadLength: Int,
    val payload: ByteArray
)

class WebSocketServer {
    private lateinit var serverSocket: ServerSocket
    private var clientCounter = 0
    private val clients = CopyOnWriteArrayList<WebSocketClientHandle>()

    fun start(port: Int) {
        serverSocket = ServerSocket(port)
        println("WebSocket сервер запущен на порту $port")

        while (true) {
            val clientSocket = serverSocket.accept()
            clientCounter++
            val clientHandle = WebSocketClientHandle(clientSocket, clientCounter, clients)
            clients.add(clientHandle)

            thread {
                clientHandle.handle()
            }
        }
    }
}

fun main() {
    val port = 9999
    val server = WebSocketServer()
    server.start(port)
}