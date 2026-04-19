package cliente;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class DLHttpClient {

    private static final String HOST = "localhost";
    private static final int PUERTO = 8081;

    public static void main(String[] args) throws InterruptedException {

        int numPeticiones = 30;
        String nombreServidor = (PUERTO == 8081) ? "Apache (bloqueante)" : "Nginx (event-driven)";

        System.out.println("=== DL HTTP Client ===");
        System.out.println("Servidor: " + nombreServidor + " → " + HOST + ":" + PUERTO);
        System.out.println("Peticiones simultáneas: " + numPeticiones);
        System.out.println("─────────────────────────────────────────");

        List<Long> tiempos = Collections.synchronizedList(new ArrayList<>());
        List<String> errores = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch latch = new CountDownLatch(numPeticiones);

        long inicioGlobal = System.currentTimeMillis();

        for (int i = 0; i < numPeticiones; i++) {
            final int peticionId = i + 1;
            new Thread(() -> {
                long inicio = System.currentTimeMillis();
                try (Socket socket = new Socket(HOST, PUERTO)) {
                    socket.setSoTimeout(5000);

                    PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
                    BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream())
                    );

                    out.println("GET / HTTP/1.0");
                    out.println("Host: " + HOST);
                    out.println();

                    StringBuilder respuesta = new StringBuilder();
                    String linea;
                    while ((linea = in.readLine()) != null) {
                        respuesta.append(linea).append("\n");
                    }

                    long duracion = System.currentTimeMillis() - inicio;
                    tiempos.add(duracion);
                    System.out.println("  [" + peticionId + "] ✓ " + duracion + "ms → "
                        + respuesta.toString().trim().split("\n")[0]);

                } catch (SocketTimeoutException e) {
                    errores.add("[" + peticionId + "] TIMEOUT");
                    System.out.println("  [" + peticionId + "] ✗ TIMEOUT");
                } catch (Exception e) {
                    errores.add("[" + peticionId + "] " + e.getMessage());
                    System.out.println("  [" + peticionId + "] ✗ ERROR: " + e.getMessage());
                } finally {
                    latch.countDown();
                }
            }).start();
        }

        latch.await(15, TimeUnit.SECONDS);
        long tiempoTotal = System.currentTimeMillis() - inicioGlobal;

        System.out.println("\n=== RESULTADOS: " + nombreServidor + " ===");
        System.out.println("Completadas: " + tiempos.size() + "/" + numPeticiones);
        System.out.println("Errores/Timeouts: " + errores.size());
        System.out.println("Tiempo total: " + tiempoTotal + "ms");

        if (!tiempos.isEmpty()) {
            long suma = tiempos.stream().mapToLong(Long::longValue).sum();
            long min  = tiempos.stream().mapToLong(Long::longValue).min().orElse(0);
            long max  = tiempos.stream().mapToLong(Long::longValue).max().orElse(0);
            System.out.println("Tiempo medio por petición: " + (suma / tiempos.size()) + "ms");
            System.out.println("Mínimo: " + min + "ms | Máximo: " + max + "ms");
        }
    }
}