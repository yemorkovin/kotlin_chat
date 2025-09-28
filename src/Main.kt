import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket



fun main() {
    val port = 9999
    val server = ServerSocket(port)

    println("Сервер запущен на порту $port")
    while (true){
        val client = server.accept()
        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
        val writer = PrintWriter(client.getOutputStream(), true)
        println(reader.toString())
        handleClient(client)
    }
}

fun handleClient(client: Socket){
    val reader = BufferedReader(InputStreamReader(client.getInputStream()))

    val clientData = StringBuilder()
    var line: String?
    do{
        line = reader.readLine()

        if(line != null && line != ""){
            clientData.append(line).append("\n")
        }
    }while(line != null && line != "")
    println("Получены данные от клиента")
    println(clientData.toString())

}

