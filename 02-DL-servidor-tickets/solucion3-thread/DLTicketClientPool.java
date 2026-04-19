import java.io.*;
import java.net.*;

/**
 * DLTicketClientPool - Cliente para la Solución 3 (Pool de hilos)
 */
public class DLTicketClientPool {

    private static final String HOST = "localhost";
    private static final int PORT = 5003;

    public static void main(String[] args) {
        System.out.println("=== DL Ticket Client (Solución 3 - Pool) ===");
        System.out.println("Conectando a " + HOST + ":" + PORT + "...");

        try (Socket socket = new Socket(HOST, PORT)) {

            BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream())
            );
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);

            System.out.println("[Server]: " + in.readLine());

            out.println("ticket");

            System.out.println("[Server]: " + in.readLine());

        } catch (ConnectException e) {
            System.err.println("No se pudo conectar. ¿Está arrancado el servidor?");
        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }
}
