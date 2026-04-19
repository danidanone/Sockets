package sin_sincronizacion;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/**
 * DLTicketServerSinSync - Servidor SIN sincronización
package DL_concurrencia.sin_sincronizacion;
 *
 * PROPÓSITO: Demostrar la condición de carrera (race condition).
 *
 * Con muchos clientes simultáneos, ticketActual++ puede dar el MISMO
 * ticket a dos clientes diferentes porque la operación no es atómica:
 *
 *   Thread A lee ticketActual = 5
 *   Thread B lee ticketActual = 5   ← mismo valor!
 *   Thread A escribe ticketActual = 6
 *   Thread B escribe ticketActual = 6
 *   → Ambos recibieron el ticket 5 ← REPETIDO
 *
 * PRUEBA:
 *   java DLMultiClient 5010
 * Ejecuta varias veces hasta ver tickets repetidos (⚠️ puede que no siempre
 * ocurra por el timing, pero es probable con 20 clientes simultáneos).
 */
public class DLTicketServerSinSync {

    private static final int PORT = 5010;
    private static final int POOL_SIZE = 10;

    // ❌ Variable NO sincronizada → condición de carrera posible
    private static int ticketActual = 1;

    public static void main(String[] args) {
        System.out.println("=== DL Ticket Server - SIN Sincronización ===");
        System.out.println("Puerto: " + PORT + " | Pool: " + POOL_SIZE + " hilos");
        System.out.println("⚠️  ticketActual NO está sincronizado → posibles tickets repetidos");

        ExecutorService pool = Executors.newFixedThreadPool(POOL_SIZE);

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket cliente = serverSocket.accept();
                pool.submit(() -> atenderCliente(cliente));
            }
        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
        } finally {
            pool.shutdown();
        }
    }

    private static void atenderCliente(Socket cliente) {
        try (
            BufferedReader in = new BufferedReader(new InputStreamReader(cliente.getInputStream()));
            PrintWriter out = new PrintWriter(cliente.getOutputStream(), true)
        ) {
            out.println("Conectado a DL Server SIN sync. Envía 'ticket'.");
            String peticion = in.readLine();

            if ("ticket".equalsIgnoreCase(peticion)) {
                // ❌ ticketActual++ NO es atómico (leer + incrementar + escribir)
                // Simulamos un pequeño retardo para aumentar la probabilidad de race condition
                int miTicket = ticketActual;
                Thread.sleep(1); // <-- pausa artificial: da más tiempo al race condition
                ticketActual = miTicket + 1;

                out.println("Tu ticket es el número: " + miTicket);
                System.out.println("[SIN SYNC] Ticket " + miTicket + " asignado a "
                    + Thread.currentThread().getName());
            }

        } catch (IOException | InterruptedException e) {
            System.err.println("Error con cliente: " + e.getMessage());
        }
    }
}
