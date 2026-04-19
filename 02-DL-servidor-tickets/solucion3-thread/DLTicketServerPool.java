import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/**
 * DLTicketServerPool - Solución 3: Servidor con POOL DE HILOS
 *
 * MEJORA SOBRE LA SOLUCIÓN 2:
 * - La solución 2 crea UN hilo por cada cliente → con 10.000 clientes
 *   habría 10.000 hilos → memoria agotada, el SO colapsa
 * - Aquí usamos un pool con un límite máximo de hilos (backpressure)
 * - Si todos los hilos están ocupados, las nuevas conexiones esperan
 *   en la cola del pool, no se rechazan
 *
 * ExecutorService tipos:
 * - newFixedThreadPool(N)   → exactamente N hilos, cola ilimitada
 * - newCachedThreadPool()   → hilos bajo demanda, sin límite (parecido a S2)
 * - newSingleThreadExecutor → 1 hilo (como S1 pero con cola)
 *
 * ⚠️ ticketActual sigue sin ser thread-safe aquí (se soluciona en 03)
 */
public class DLTicketServerPool {

    private static final int PORT = 5003;
    private static final int MAX_HILOS = 5; // máximo de clientes simultáneos

    // ⚠️ Todavía sin sincronización (se arregla en 03-DL-concurrencia)
    private static int ticketActual = 1;

    public static void main(String[] args) {
        System.out.println("=== DL Ticket Server - Solución 3 (Thread Pool) ===");
        System.out.println("Puerto: " + PORT);
        System.out.println("Pool de " + MAX_HILOS + " hilos máximo.");

        // Pool de hilos con límite: máximo MAX_HILOS clientes simultáneos
        ExecutorService pool = Executors.newFixedThreadPool(MAX_HILOS);

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {

            System.out.println("Servidor arrancado. Esperando clientes...");

            while (true) {
                // accept() sigue en el hilo principal
                Socket cliente = serverSocket.accept();
                System.out.println("Cliente conectado: " + cliente.getInetAddress()
                    + " | Enviando al pool...");

                // En lugar de new Thread().start(), enviamos la tarea al pool
                // Si el pool tiene hilos libres → ejecuta inmediatamente
                // Si todos están ocupados → la tarea espera en cola
                pool.submit(() -> atenderCliente(cliente));
            }

        } catch (IOException e) {
            System.err.println("Error en servidor: " + e.getMessage());
        } finally {
            // Cierre ordenado del pool: espera que terminen las tareas en curso
            pool.shutdown();
            System.out.println("Pool cerrado.");
        }
    }

    private static void atenderCliente(Socket cliente) {
        String hiloNombre = Thread.currentThread().getName();
        System.out.println("[" + hiloNombre + "] Atendiendo cliente...");

        try (
            BufferedReader in = new BufferedReader(new InputStreamReader(cliente.getInputStream()));
            PrintWriter out = new PrintWriter(cliente.getOutputStream(), true)
        ) {
            out.println("Conectado al DL Ticket Server v3 (Pool de " + MAX_HILOS + " hilos). Envía 'ticket'.");

            String peticion = in.readLine();

            if ("ticket".equalsIgnoreCase(peticion)) {
                int miTicket = ticketActual++; // ⚠️ no thread-safe aún
                out.println("Tu ticket es el número: " + miTicket);
                System.out.println("[" + hiloNombre + "] Ticket " + miTicket + " asignado.");
            } else {
                out.println("Petición no reconocida.");
            }

        } catch (IOException e) {
            System.err.println("[" + hiloNombre + "] Error: " + e.getMessage());
        }
    }
}
