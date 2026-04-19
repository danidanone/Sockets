import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * DLMultiClient - Cliente que simula MÚLTIPLES peticiones simultáneas
 *
 * Este cliente lanza N hilos a la vez, cada uno pide un ticket al servidor.
 * Al final compara todos los tickets recibidos para detectar REPETIDOS.
 *
 * Úsalo contra las 3 versiones de servidor para ver la diferencia:
 *   - Sin sincronización  → tickets repetidos probables
 *   - Con synchronized    → tickets únicos garantizados
 *   - Con Atomic          → tickets únicos garantizados (más eficiente)
 *
 * Cambia PORT según el servidor que quieras probar:
 *   5010 = sin sincronización
 *   5011 = con synchronized
 *   5012 = con atomic
 */
public class DLMultiClient {

    private static final String HOST = "localhost";
    private static int PORT = 5012; // Cambia según el servidor a probar

    private static final int NUM_CLIENTES = 20; // número de peticiones simultáneas

    public static void main(String[] args) throws InterruptedException {

        // Permitir pasar el puerto como argumento: java DLMultiClient 5011
        if (args.length > 0) {
            PORT = Integer.parseInt(args[0]);
        }

        System.out.println("=== DL Multi Client ===");
        System.out.println("Lanzando " + NUM_CLIENTES + " clientes simultáneos al puerto " + PORT);
        System.out.println("-----------------------------------------------");

        // Lista thread-safe para recoger los tickets recibidos
        List<Integer> ticketsRecibidos = Collections.synchronizedList(new ArrayList<>());
        List<String> errores = Collections.synchronizedList(new ArrayList<>());

        // CountDownLatch: espera a que todos los hilos terminen
        CountDownLatch latch = new CountDownLatch(NUM_CLIENTES);

        // Lanzamos todos los clientes a la vez
        for (int i = 0; i < NUM_CLIENTES; i++) {
            final int clienteId = i + 1;
            new Thread(() -> {
                try (Socket socket = new Socket(HOST, PORT)) {
                    BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream())
                    );
                    PrintWriter out = new PrintWriter(socket.getOutputStream(), true);

                    in.readLine(); // bienvenida
                    out.println("ticket");

                    String respuesta = in.readLine();
                    // Extraemos solo el número del ticket de la respuesta
                    String[] partes = respuesta.split(": ");
                    int ticket = Integer.parseInt(partes[partes.length - 1].trim());

                    ticketsRecibidos.add(ticket);
                    System.out.println("  Cliente " + clienteId + " → Ticket #" + ticket);

                } catch (Exception e) {
                    errores.add("Cliente " + clienteId + ": " + e.getMessage());
                } finally {
                    latch.countDown();
                }
            }).start();
        }

        // Esperamos a que todos los hilos terminen (máximo 10 segundos)
        latch.await(10, TimeUnit.SECONDS);

        // Análisis de resultados
        System.out.println("\n=== RESULTADO ===");
        System.out.println("Tickets recibidos: " + ticketsRecibidos.size() + "/" + NUM_CLIENTES);

        // Detectar tickets repetidos
        Set<Integer> unicos = new HashSet<>(ticketsRecibidos);
        int repetidos = ticketsRecibidos.size() - unicos.size();

        if (repetidos > 0) {
            System.out.println("⚠️  TICKETS REPETIDOS DETECTADOS: " + repetidos);
            // Mostrar cuáles se repiten
            Map<Integer, Integer> frecuencia = new HashMap<>();
            for (int t : ticketsRecibidos) {
                frecuencia.merge(t, 1, Integer::sum);
            }
            frecuencia.forEach((ticket, veces) -> {
                if (veces > 1) {
                    System.out.println("   Ticket #" + ticket + " asignado " + veces + " veces!");
                }
            });
        } else {
            System.out.println("✅  Todos los tickets son únicos. Sin repetidos.");
        }

        if (!errores.isEmpty()) {
            System.out.println("\nErrores:");
            errores.forEach(e -> System.out.println("  " + e));
        }
    }
}
