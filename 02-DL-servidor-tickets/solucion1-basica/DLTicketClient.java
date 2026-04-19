import java.io.*;
import java.net.*;

/**
 * DLTicketClient - Cliente para el servidor de tickets
 *
 * Sirve para las 3 soluciones (solo cambia el puerto si es necesario).
 *
 * PRUEBA SOLUCIÓN 1:
 * 1. Arrancar DLTicketServer (solución 1)
 * 2. Abrir telnet: telnet localhost 5001  → ocupa el servidor sin enviar nada
 * 3. Ejecutar este cliente → verás que NO recibe ticket (el servidor está bloqueado)
 */
public class DLTicketClient {

    private static final String HOST = "localhost";
    private static final int PORT = 5001;

    public static void main(String[] args) {
        System.out.println("=== DL Ticket Client ===");
        System.out.println("Conectando a " + HOST + ":" + PORT + "...");

        try (Socket socket = new Socket(HOST, PORT)) {

            BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream())
            );
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);

            // Mensaje de bienvenida
            System.out.println("[Server]: " + in.readLine());

            // Pedimos un ticket
            System.out.println("Enviando petición de ticket...");
            out.println("ticket");

            // Leemos la respuesta
            String respuesta = in.readLine();
            System.out.println("[Server]: " + respuesta);

        } catch (ConnectException e) {
            System.err.println("No se pudo conectar. ¿Está arrancado el servidor?");
        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }
}
