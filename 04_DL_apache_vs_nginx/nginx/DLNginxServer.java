
import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.channels.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * DLNginxServer - Simula el modelo de Nginx
 *
 * MODELO NGINX (event-driven):
 * ───────────────────────────
 * Según la teoría:
 *   - Usa pocos procesos (uno por CPU normalmente)
 *   - NO crea un hilo por conexión
 *   - Usa I/O NO bloqueante + event loop
 *   - En Linux usa epoll; aquí usamos Java NIO (Selector) que es equivalente
 *
 * El Selector de Java NIO es el equivalente a epoll de Linux:
 *   - Registramos N sockets en el Selector
 *   - selector.select() bloquea hasta que ALGUNO tenga datos listos
 *   - El SO nos avisa → procesamos solo los que están listos
 *   - Un solo hilo atiende miles de conexiones
 *
 * Equivalencia con epoll:
 *   epoll_create()  ≈  Selector.open()
 *   epoll_ctl()     ≈  channel.register(selector, SelectionKey.OP_READ)
 *   epoll_wait()    ≈  selector.select()
 *
 * Puerto: 8081
 *
 * Ventajas del modelo:
 *   ✔  Mucho menor consumo de memoria
 *   ✔  Mucho mejor para miles de conexiones simultáneas
 *   ✔  Sin coste de cambio de contexto entre hilos
 *   ❌  Código más complejo
 *   ❌  Si una tarea bloquea el hilo → bloquea TODAS las conexiones
 */
public class DLNginxServer {

    private static final int PORT = 8081;
    private static final AtomicInteger peticionesAtendidas = new AtomicInteger(0);

    // Pool pequeño para tareas "pesadas" (equivale a los worker threads de Nginx)
    // El event loop delega trabajo bloqueante aquí para no bloquearse él mismo
    private static final ExecutorService workerPool = Executors.newFixedThreadPool(2);

    public static void main(String[] args) throws IOException {
        System.out.println("╔══════════════════════════════════════╗");
        System.out.println("║      DL Nginx Server (simulado)      ║");
        System.out.println("║  Modelo: event-driven (NIO Selector) ║");
        System.out.println("║  Puerto: " + PORT + " | 1 hilo event loop   ║");
        System.out.println("╚══════════════════════════════════════╝");
        System.out.println();
        System.out.println("Un solo event loop atiende todas las conexiones.");
        System.out.println("Selector NIO ≈ epoll de Linux\n");

        // Abrimos el Selector (≈ epoll_create)
        Selector selector = Selector.open();

        // ServerSocketChannel en modo NO bloqueante (≈ socket() + bind() + listen())
        ServerSocketChannel serverChannel = ServerSocketChannel.open();
        serverChannel.bind(new InetSocketAddress(PORT));
        serverChannel.configureBlocking(false); // ← clave: NO bloqueante

        // Registramos el servidor en el selector para aceptar conexiones (≈ epoll_ctl)
        serverChannel.register(selector, SelectionKey.OP_ACCEPT);

        System.out.println("[NGINX] Event loop arrancado. Esperando conexiones...\n");

        // EVENT LOOP — un solo hilo gestiona TODAS las conexiones
        while (true) {
            // selector.select() ≈ epoll_wait()
            // Bloquea hasta que ALGÚN canal tenga un evento listo
            selector.select();

            // Procesamos solo los canales que tienen eventos pendientes
            Set<SelectionKey> keysListas = selector.selectedKeys();
            Iterator<SelectionKey> iter = keysListas.iterator();

            while (iter.hasNext()) {
                SelectionKey key = iter.next();
                iter.remove(); // importante: quitarlo del set procesado

                if (key.isAcceptable()) {
                    // Nueva conexión entrante (≈ accept())
                    aceptarConexion(selector, serverChannel);

                } else if (key.isReadable()) {
                    // Un canal tiene datos listos para leer (el SO nos avisó)
                    procesarPeticion(key);
                }
            }
        }
    }

    /**
     * Acepta la nueva conexión y la registra en el selector.
     * El hilo NO se bloquea esperando datos → vuelve al event loop inmediatamente.
     */
    private static void aceptarConexion(Selector selector,
                                         ServerSocketChannel serverChannel) throws IOException {
        SocketChannel clientChannel = serverChannel.accept();
        if (clientChannel != null) {
            clientChannel.configureBlocking(false); // también no bloqueante
            // Registramos para saber cuando tenga datos listos (≈ epoll_ctl OP_READ)
            clientChannel.register(selector, SelectionKey.OP_READ);
            System.out.println("[NGINX] Nueva conexión aceptada: "
                + clientChannel.getRemoteAddress() + " | Total en selector: activas");
        }
    }

    /**
     * El SO nos avisó que este canal tiene datos.
     * Leemos la petición y delegamos la respuesta a un worker (para no bloquear el loop).
     */
    private static void procesarPeticion(SelectionKey key) {
        SocketChannel canal = (SocketChannel) key.channel();
        key.cancel(); // cancelamos el registro (ya no necesitamos escuchar este canal)

        // Delegamos al worker pool para no bloquear el event loop
        workerPool.submit(() -> {
            int numPeticion = peticionesAtendidas.incrementAndGet();
            try {
                // Convertimos a streams clásicos para simplificar la lectura
                Socket socket = canal.socket();
                BufferedReader in  = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                PrintWriter    out = new PrintWriter(socket.getOutputStream(), true);

                // Leer petición HTTP
                String lineaPeticion = in.readLine();
                String linea;
                while ((linea = in.readLine()) != null && !linea.isEmpty()) {
                    // consumimos cabeceras
                }

                System.out.println("[NGINX][event-loop→worker] Petición #" + numPeticion
                    + " → " + lineaPeticion);

                // Simular el mismo tiempo de procesamiento que Apache
                Thread.sleep(100);

                // Respuesta HTTP
                String cuerpo = "<html><body>"
                    + "<h1>DL Nginx Server</h1>"
                    + "<p>Petición #" + numPeticion + " atendida por event loop.</p>"
                    + "<p>Modelo: <strong>event-driven (NIO Selector ≈ epoll)</strong></p>"
                    + "<p>Un hilo principal gestiona todas las conexiones.</p>"
                    + "</body></html>";

                out.println("HTTP/1.0 200 OK");
                out.println("Content-Type: text/html; charset=UTF-8");
                out.println("Content-Length: " + cuerpo.length());
                out.println("Server: DL-Nginx-Simulado/1.0");
                out.println();
                out.println(cuerpo);

                socket.close();
                System.out.println("[NGINX] Petición #" + numPeticion + " → respondida");

            } catch (IOException | InterruptedException e) {
                System.err.println("[NGINX] Error: " + e.getMessage());
            }
        });
    }
}
