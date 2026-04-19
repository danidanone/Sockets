import java.io.*;
import java.net.*;

/**
 * DLTicketServer - Solución 1: Servidor ITERATIVO (sin concurrencia)
 *
 * PROBLEMA DE ESTA VERSIÓN:
 * - Solo atiende UN cliente a la vez
 * - Si un cliente se conecta y no envía nada → el servidor se queda
 *   bloqueado en readLine() y NINGÚN otro cliente puede conectarse
 *
 * PRUEBA CON TELNET:
 * 1. Arrancar este servidor
 * 2. Abrir terminal 2: telnet localhost 5001  → ocupa el servidor
 * 3. Abrir terminal 3: java DLTicketClient    → NO recibe ticket, espera
 *
 * Esto demuestra que el I/O bloqueante sin concurrencia es un problema real.
 */
public class DLTicketServer {

    private static final int PORT = 5001;
    private static int ticketActual = 1; // contador global de tickets

    public static void main(String[] args) {
        System.out.println("=== DL Ticket Server - Solución 1 (Iterativa) ===");
        System.out.println("Puerto: " + PORT);
        System.out.println("AVISO: Solo atiende un cliente a la vez. Sin concurrencia.");

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {

            // Bucle infinito: acepta clientes uno por uno (iterativo)
            while (true) {
                System.out.println("\nEsperando conexión...");

                // accept() bloquea hasta que alguien se conecta
                Socket cliente = serverSocket.accept();
                System.out.println("Cliente conectado: " + cliente.getInetAddress());

                // Aquí el servidor se BLOQUEA hasta que este cliente envíe algo
                // Si el cliente (o telnet) no envía nada → nadie más puede entrar
                atenderCliente(cliente);
            }

        } catch (IOException e) {
            System.err.println("Error en servidor: " + e.getMessage());
        }
    }

    /**
     * Atiende a UN cliente: lee su petición y le da un ticket.
     * Bloqueante: el servidor espera aquí hasta que el cliente envíe datos.
     */
    private static void atenderCliente(Socket cliente) {
        try (
            BufferedReader in = new BufferedReader(new InputStreamReader(cliente.getInputStream()));
            PrintWriter out = new PrintWriter(cliente.getOutputStream(), true)
        ) {
            out.println("Conectado al DL Ticket Server. Envía 'ticket' para obtener uno.");

            // readLine() es BLOQUEANTE → si el cliente no envía nada, nos quedamos aquí
            String peticion = in.readLine();
            System.out.println("Petición recibida: " + peticion);

            if ("ticket".equalsIgnoreCase(peticion)) {
                int miTicket = ticketActual++;
                out.println("Tu ticket es el número: " + miTicket);
                System.out.println("Ticket " + miTicket + " asignado.");
            } else {
                out.println("Petición no reconocida. Envía 'ticket'.");
            }

        } catch (IOException e) {
            System.err.println("Error con cliente: " + e.getMessage());
        }

        System.out.println("Cliente desconectado.");
    }
}
