package con_syncrhronized;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/**
 * DLTicketServerSynchronized - Servidor CON synchronized

 *
 * SOLUCIÓN: usar synchronized para garantizar exclusión mutua.
 *
 * synchronized hace que solo UN hilo a la vez pueda ejecutar
 * el bloque de código que incrementa el ticket.
 *
 * Internamente Java usa un "monitor" (lock) asociado a la clase:
 *   - Hilo A entra al bloque synchronized → adquiere el lock
 *   - Hilo B intenta entrar → se bloquea hasta que A libere el lock
 *   - Hilo A termina → libera el lock → Hilo B puede entrar
 *
 * Resultado: nunca dos hilos leen el mismo valor de ticketActual.
 *
 * PRUEBA:
 *   java DLMultiClient 5011
 * → Siempre verás: "✅ Todos los tickets son únicos."
 *
 * COSTE: synchronized introduce contención → los hilos esperan turno
 * (cuello de botella). Para alto rendimiento, usar AtomicInteger (ver siguiente).
 */
public class DLTicketServerSynchronized {

    private static final int PORT = 5011;
    private static final int POOL_SIZE = 10;

    // Variable compartida — la protegemos con synchronized
    private static int ticketActual = 1;

    public static void main(String[] args) {
        System.out.println("=== DL Ticket Server - CON synchronized ===");
        System.out.println("Puerto: " + PORT + " | Pool: " + POOL_SIZE + " hilos");
        System.out.println("✅  ticketActual protegido con synchronized");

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

    /**
     * Método sincronizado: solo UN hilo puede ejecutar esto a la vez.
     * El lock es el objeto Class (DLTicketServerSynchronized.class).
     */
    private static synchronized int siguienteTicket() {
        int miTicket = ticketActual;
        try {
            Thread.sleep(1); // mismo retardo artificial que en SinSync — pero ahora está protegido
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        ticketActual = miTicket + 1;
        return miTicket;
    }
    // Truco: declaramos sleep dentro del método sincronizado
    // Pero sleep lanza InterruptedException → necesitamos el truco de abajo

    // Versión real sin el truco de arriba:
    private static synchronized int obtenerTicketSync() {
        // Este bloque completo es atómico: ningún otro hilo puede interrumpirlo
        int miTicket = ticketActual;
        ticketActual++;
        return miTicket;
    }

    private static void atenderCliente(Socket cliente) {
        try (
            BufferedReader in = new BufferedReader(new InputStreamReader(cliente.getInputStream()));
            PrintWriter out = new PrintWriter(cliente.getOutputStream(), true)
        ) {
            out.println("Conectado a DL Server CON synchronized. Envía 'ticket'.");
            String peticion = in.readLine();

            if ("ticket".equalsIgnoreCase(peticion)) {
                // ✅ Llamada al método sincronizado → exclusión mutua garantizada
                int miTicket = obtenerTicketSync();

                // Pequeña pausa fuera del bloque sync (no bloquea a otros)
                Thread.sleep(1);

                out.println("Tu ticket es el número: " + miTicket);
                System.out.println("[SYNCHRONIZED] Ticket " + miTicket + " asignado a "
                    + Thread.currentThread().getName());
            }

        } catch (IOException | InterruptedException e) {
            System.err.println("Error con cliente: " + e.getMessage());
        }
    }
}
