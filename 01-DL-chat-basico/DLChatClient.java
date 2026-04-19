import java.io.*;
import java.net.*;

/**
 * DLChatClient - Cliente de chat básico TCP
 *
 * Características:
 * - Pide el nombre del usuario al arrancar
 * - Envía múltiples mensajes al servidor en la misma conexión
 * - Cierre ordenado: envía "exit" para indicar al servidor que cierre
 * - Lee las respuestas del servidor en tiempo real (Full-duplex)
 */
public class DLChatClient {

    private static final String HOST = "localhost";
    private static final int PORT = 5000;

    public static void main(String[] args) {
        System.out.println("=== DL Chat Client ===");

        BufferedReader teclado = new BufferedReader(new InputStreamReader(System.in));

        // Pedimos el nombre antes de conectar
        String nombre = "";
        try {
            System.out.print("¿Cuál es tu nombre? ");
            nombre = teclado.readLine();
            if (nombre == null || nombre.isBlank()) nombre = "Anónimo";
        } catch (IOException e) {
            nombre = "Anónimo";
        }

        System.out.println("Hola " + nombre + "! Conectando a " + HOST + ":" + PORT + "...");

        try (Socket socket = new Socket(HOST, PORT)) {

            System.out.println("Conectado al servidor!");

            BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream())
            );
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);

            // Mensaje de bienvenida del servidor
            System.out.println("[Server]: " + in.readLine());

            String mensajeUsuario;

            while (true) {
                System.out.print(nombre + ": ");
                mensajeUsuario = teclado.readLine();

                if (mensajeUsuario == null) break;

                // Enviamos el mensaje con el nombre delante
                out.println("[" + nombre + "]: " + mensajeUsuario);

                // Cierre ordenado
                if (mensajeUsuario.equalsIgnoreCase("exit")) {
                    System.out.println("[Server]: " + in.readLine());
                    System.out.println("Cerrando cliente...");
                    break;
                }

                // Respuesta del servidor
                String respuesta = in.readLine();
                System.out.println(respuesta);
            }

        } catch (ConnectException e) {
            System.err.println("No se pudo conectar al servidor. ¿Está arrancado el DLChatServer?");
        } catch (IOException e) {
            System.err.println("Error en el cliente: " + e.getMessage());
            e.printStackTrace();
        }

        System.out.println("Cliente finalizado.");
    }
}