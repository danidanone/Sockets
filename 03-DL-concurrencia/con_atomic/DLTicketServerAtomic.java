package con_atomic;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * DLTicketServerAtomic - Servidor CON AtomicInteger
package DL_concurrencia.con_atomic;
 *
 * MEJORA SOBRE synchronized:
 * AtomicInteger usa instrucciones CAS (Compare-And-Swap) del procesador,
 * que son atómicas a nivel de hardware. No necesita un lock de Java.
 *
 * Comparativa:
 *
 *   synchronized:
 *     - Adquiere un lock de JVM
 *     - Los demás hilos se bloquean y esperan
 *     - Mayor contención en alta concurrencia
 *     - Más overhead de contexto de cambio de hilo
 *
 *   AtomicInteger:
 *     - Operación CAS a nivel de CPU (sin lock de JVM)
 *     - Si otro hilo modificó el valor → reintenta (no se bloquea)
 *     - Mejor rendimiento en alta concurrencia
 *     - Código más limpio y expresivo
 *
 * CAS (Compare-And-Swap) conceptualmente:
 *   while (true) {
 *     int valorActual = ticket.get();
 *     int nuevoValor = valorActual + 1;
 *     if (ticket.compareAndSet(valorActual, nuevoValor)) break; // éxito atómico
 *     // si otro hilo cambió el valor → reintenta
 *   }
 *
 * PRUEBA:
 *   java DLMultiClient 5012
 * → Siempre "✅ Todos los tickets son únicos."
 * → Y más rápido que synchronized con muchos hilos.
 */
public class DLTicketServerAtomic {

    private static final int PORT = 5012;
    private static final int POOL_SIZE = 10;

    // ✅ AtomicInteger: operaciones atómicas sin lock explícito
    private static final AtomicInteger ticketActual = new AtomicInteger(1);

    public static void main(String[] args) {
        System.out.println("=== DL Ticket Server - CON AtomicInteger ===");
        System.out.println("Puerto: " + PORT + " | Pool: " + POOL_SIZE + " hilos");
        System.out.println("✅  ticketActual protegido con AtomicInteger (CAS)");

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
            out.println("Conectado a DL Server CON Atomic. Envía 'ticket'.");
            String peticion = in.readLine();

            if ("ticket".equalsIgnoreCase(peticion)) {
                // ✅ getAndIncrement() es atómico a nivel de hardware (CAS)
                // Equivale a ticketActual++ pero de forma completamente thread-safe
                int miTicket = ticketActual.getAndIncrement();

                out.println("Tu ticket es el número: " + miTicket);
                System.out.println("[ATOMIC] Ticket " + miTicket + " asignado a "
                    + Thread.currentThread().getName());
            }

        } catch (IOException e) {
            System.err.println("Error con cliente: " + e.getMessage());
        }
    }
}
