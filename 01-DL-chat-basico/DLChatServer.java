import java.io.*;
import java.net.*;

/**
 * DLChatServer - Servidor de chat básico TCP
 *
 * Características:
 * - Soporta múltiples mensajes en la misma sesión
 * - Cierre ordenado: el cliente envía "exit" para cerrar la conexión
 * - Full-duplex: el servidor puede enviar y recibir mensajes
 *
 * Flujo TCP (handshake que ocurre internamente):
 *   1. SYN  (cliente → servidor)
 *   2. SYN-ACK (servidor → cliente)
 *   3. ACK  (cliente → servidor)
 */
public class DLChatServer {

    private static final int PORT = 5000;

    public static void main(String[] args) {
        System.out.println("=== DL Chat Server ===");
        System.out.println("Escuchando en puerto " + PORT + "...");

        // ServerSocket = socket del lado servidor
        // Equivale a: socket() + bind() + listen()
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {

            // accept() bloquea hasta que un cliente se conecta
            // Devuelve un nuevo socket dedicado a esa conexión
            Socket clientSocket = serverSocket.accept();
            System.out.println("Cliente conectado desde: " + clientSocket.getInetAddress());

            // Streams para leer y escribir (Full-duplex)
            BufferedReader in = new BufferedReader(
                new InputStreamReader(clientSocket.getInputStream())
            );
            PrintWriter out = new PrintWriter(clientSocket.getOutputStream(), true);

            out.println("Bienvenido al DL Chat Server! Escribe 'exit' para salir.");

            String mensajeCliente;

            // Bucle para soportar MÚLTIPLES MENSAJES en la misma sesión
            while ((mensajeCliente = in.readLine()) != null) {

                System.out.println("[Cliente]: " + mensajeCliente);

                // CIERRE ORDENADO: si el cliente manda "exit", cerramos limpiamente
                if (mensajeCliente.equalsIgnoreCase("exit")) {
                    System.out.println("Cliente solicitó cierre ordenado. Cerrando conexión...");
                    out.println("Hasta luego! Conexión cerrada por el servidor.");
                    break; // salimos del bucle → el try-with-resources cierra el socket
                }

                // Echo: el servidor devuelve el mensaje al cliente
                String respuesta = "[Server] Echo: " + mensajeCliente;
                out.println(respuesta);
                System.out.println("[Server envió]: " + respuesta);
            }

            System.out.println("Conexión cerrada correctamente.");

        } catch (IOException e) {
            System.err.println("Error en el servidor: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
