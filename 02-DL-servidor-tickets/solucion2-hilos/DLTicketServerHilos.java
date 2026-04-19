import java.io.*;
import java.net.*;

/**
 * DLTicketServerHilos - Solución 2: Servidor CONCURRENTE con hilos
 *
 * SOLUCIÓN AL PROBLEMA DE LA VERSIÓN 1:
 * - Por cada cliente que se conecta → se crea un nuevo Thread
 * - El hilo principal vuelve inmediatamente al accept()
 * - Aunque un cliente se quede "colgado" sin enviar nada,
 *   los demás clientes SÍ pueden conectarse y recibir su ticket
 *
 * PRUEBA:
 * 1. Arrancar este servidor
 * 2. telnet localhost 5002  → ocupa un hilo pero NO bloquea el servidor
 * 3. java DLTicketClient    → recibe su ticket igualmente ✓
 *
 * PROBLEMA NUEVO que aparece aquí:
 * - El contador ticketActual es compartido entre todos los hilos
 * - Con muchos clientes simultáneos puede haber condición de carrera
 *   → dos clientes podrían recibir el MISMO ticket
 * - Esto se resuelve en la carpeta 03-DL-concurrencia
 */
public class DLTicketServerHilos {

    private static final int PORT = 5002;

    // ⚠️ Variable compartida entre hilos → riesgo de condición de carrera
    private static int ticketActual = 1;

    public static void main(String[] args) {
        System.out.println("=== DL Ticket Server - Solución 2 (Hilos) ===");
        System.out.println("Puerto: " + PORT);
        System.out.println("Cada cliente se atiende en su propio hilo.");

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {

            while (true) {
                System.out.println("\nEsperando conexión...");

                // accept() sigue siendo bloqueante, pero en cuanto llega un cliente...
                Socket cliente = serverSocket.accept();
                System.out.println("Cliente conectado: " + cliente.getInetAddress()
                    + " | Hilo principal vuelve a accept() inmediatamente");

                // ...creamos un nuevo hilo para atenderlo y volvemos al accept() YA
                Thread hilo = new Thread(() -> atenderCliente(cliente));
                hilo.start();

                // El hilo principal NO espera → puede aceptar el siguiente cliente
            }

        } catch (IOException e) {
            System.err.println("Error en servidor: " + e.getMessage());
        }
    }

    /**
     * Este método se ejecuta en un hilo separado por cada cliente.
     * Si el cliente no envía nada, solo bloquea SU hilo, no el servidor.
     */
    private static void atenderCliente(Socket cliente) {
        String hiloNombre = Thread.currentThread().getName();
        System.out.println("[" + hiloNombre + "] Atendiendo cliente...");

        try (
            BufferedReader in = new BufferedReader(new InputStreamReader(cliente.getInputStream()));
            PrintWriter out = new PrintWriter(cliente.getOutputStream(), true)
        ) {
            out.println("Conectado al DL Ticket Server v2 (Hilos). Envía 'ticket'.");

            String peticion = in.readLine();

            if ("ticket".equalsIgnoreCase(peticion)) {
                // ⚠️ Sin sincronización: ticketActual++ NO es atómico
                // Puede haber condición de carrera con muchos hilos
                int miTicket = ticketActual++;
                out.println("Tu ticket es el número: " + miTicket);
                System.out.println("[" + hiloNombre + "] Ticket " + miTicket + " asignado.");
            } else {
                out.println("Petición no reconocida.");
            }

        } catch (IOException e) {
            System.err.println("[" + hiloNombre + "] Error: " + e.getMessage());
        }

        System.out.println("[" + hiloNombre + "] Cliente desconectado.");
    }
}
