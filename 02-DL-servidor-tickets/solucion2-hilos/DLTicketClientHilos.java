import java.io.*;
import java.net.*;

/**
 * DLTicketClientHilos - Cliente para la Solución 2 (Hilos)
 *
 * DIFERENCIA VS SOLUCIÓN 1:
 * Aunque el telnet esté conectado y no envíe nada, este cliente
 * SÍ recibirá su ticket porque el servidor ya usa hilos.
 */
public class DLTicketClientHilos {

    private static final String HOST = "localhost";
    private static final int PORT = 5002;

    public static void main(String[] args) {
        System.out.println("=== DL Ticket Client (Solución 2 - Hilos) ===");
        System.out.println("Conectando a " + HOST + ":" + PORT + "...");

        try (Socket socket = new Socket(HOST, PORT)) {

            BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream())
            );
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);

            System.out.println("[Server]: " + in.readLine());

            System.out.println("Enviando petición de ticket...");
            out.println("ticket");

            String respuesta = in.readLine();
            System.out.println("[Server]: " + respuesta);

        } catch (ConnectException e) {
            System.err.println("No se pudo conectar. ¿Está arrancado el servidor?");
        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }
}
