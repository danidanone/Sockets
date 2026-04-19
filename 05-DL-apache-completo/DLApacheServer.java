import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.*;

/**
 * ============================================================
 * DLApacheServer.java — Simulador de Apache HTTP Server
 * Práctica: Servidor Apache completo con Sockets Java
 * Alumno: DL
 * ============================================================
 *
 * Características implementadas:
 * ✔ Socket TCP (ServerSocket) escuchando en múltiples puertos
 * ✔ VirtualHosts (distinción por cabecera Host:)
 * ✔ Servicio de ficheros estáticos (HTML, CSS, JS, imágenes)
 * ✔ Soporte HTTP/1.1 con Keep-Alive
 * ✔ Directivas DLhttpd.conf (cargadas en tiempo de ejecución)
 * ✔ Logs de acceso en Combined Log Format (como Apache real)
 * ✔ Logs de error
 * ✔ Redirección 301 HTTP → HTTPS (configurable)
 * ✔ Multithreading (ThreadPoolExecutor = MPM Worker simulado)
 * ✔ Cabeceras de seguridad (HSTS, X-Frame-Options…)
 * ✔ Tipos MIME
 * ✔ Respuestas 200, 301, 400, 404, 405, 500
 * ✔ Simulación de SSL (flag: en producción se usaría SSLServerSocket)
 *
 * Ejecución:
 *   javac DLApacheServer.java
 *   java DLApacheServer [ruta/a/DLhttpd.conf]
 *
 * Prueba rápida con curl:
 *   curl -H "Host: www.sitio1.local" http://localhost:8080/
 *   curl -H "Host: www.sitio2.local" http://localhost:8080/
 *
 * O en el navegador:
 *   Añade en /etc/hosts (Linux/Mac) o C:\Windows\System32\drivers\etc\hosts (Windows):
 *     127.0.0.1  www.sitio1.local
 *     127.0.0.1  www.sitio2.local
 *   Y abre: http://www.sitio1.local:8080
 * ============================================================
 */
public class DLApacheServer {

    // ──────────────────────────────────────────────────────
    // Rutas base del proyecto
    // ──────────────────────────────────────────────────────
    private static final String BASE_DIR       = "05-DL-apache-completo";
    private static final String SITIO1_DIR     = BASE_DIR + "/sitio1";
    private static final String SITIO2_DIR     = BASE_DIR + "/sitio2";
    private static final String LOGS_DIR       = BASE_DIR + "/logs";
    private static final String ACCESS_LOG     = LOGS_DIR + "/access_log";
    private static final String ERROR_LOG      = LOGS_DIR + "/error_log";

    // ──────────────────────────────────────────────────────
    // Configuración por defecto (se sobreescribe con DLhttpd.conf)
    // ──────────────────────────────────────────────────────
    private static final int    DEFAULT_HTTP_PORT   = 8080;
    private static final int    DEFAULT_HTTPS_PORT  = 8443;
    private static final String DEFAULT_SERVER_NAME = "localhost";
    private static final int    THREAD_POOL_SIZE    = 50;
    private static final int    KEEP_ALIVE_TIMEOUT_MS = 5000;

    // ──────────────────────────────────────────────────────
    // Tipos MIME
    // ──────────────────────────────────────────────────────
    private static final Map<String, String> MIME_TYPES = new HashMap<>();
    static {
        MIME_TYPES.put("html", "text/html; charset=UTF-8");
        MIME_TYPES.put("htm",  "text/html; charset=UTF-8");
        MIME_TYPES.put("css",  "text/css");
        MIME_TYPES.put("js",   "application/javascript");
        MIME_TYPES.put("json", "application/json");
        MIME_TYPES.put("png",  "image/png");
        MIME_TYPES.put("jpg",  "image/jpeg");
        MIME_TYPES.put("jpeg", "image/jpeg");
        MIME_TYPES.put("gif",  "image/gif");
        MIME_TYPES.put("svg",  "image/svg+xml");
        MIME_TYPES.put("ico",  "image/x-icon");
        MIME_TYPES.put("txt",  "text/plain");
        MIME_TYPES.put("pdf",  "application/pdf");
    }

    // ══════════════════════════════════════════════════════
    // Clase VirtualHost
    // ══════════════════════════════════════════════════════
    static class VirtualHost {
        String   serverName;
        String[] serverAliases;
        String   documentRoot;
        int      port;
        boolean  ssl;
        boolean  redirectToHttps;
        String   accessLog;
        String   errorLog;

        VirtualHost(String serverName, String documentRoot, int port, boolean ssl) {
            this.serverName    = serverName;
            this.documentRoot  = documentRoot;
            this.port          = port;
            this.ssl           = ssl;
            this.serverAliases = new String[0];
            this.accessLog     = ACCESS_LOG;
            this.errorLog      = ERROR_LOG;
        }

        boolean matches(String host) {
            if (host == null) return false;
            String h = host.split(":")[0].toLowerCase().trim();
            if (h.equals(serverName.toLowerCase())) return true;
            for (String alias : serverAliases) {
                if (h.equals(alias.toLowerCase())) return true;
            }
            return false;
        }

        @Override
        public String toString() {
            return String.format("VirtualHost{name=%s, port=%d, ssl=%b, root=%s}",
                serverName, port, ssl, documentRoot);
        }
    }

    // ══════════════════════════════════════════════════════
    // Clase ServerConfig — parsea DLhttpd.conf
    // ══════════════════════════════════════════════════════
    static class ServerConfig {
        String serverName    = DEFAULT_SERVER_NAME;
        String documentRoot  = SITIO1_DIR;
        int    httpPort      = DEFAULT_HTTP_PORT;
        int    httpsPort     = DEFAULT_HTTPS_PORT;
        String globalErrorLog  = ERROR_LOG;
        String globalAccessLog = ACCESS_LOG;
        List<VirtualHost> virtualHosts = new ArrayList<>();
        boolean keepAlive        = true;
        int     keepAliveTimeout = KEEP_ALIVE_TIMEOUT_MS;

        static ServerConfig load(String confPath) {
            ServerConfig cfg = new ServerConfig();
            if (confPath == null) {
                System.out.println("[DLConfig] Sin fichero de configuración, usando valores por defecto.");
                return cfg;
            }
            File f = new File(confPath);
            if (!f.exists()) {
                System.out.println("[DLConfig] No se encontró: " + confPath + ". Usando por defecto.");
                return cfg;
            }
            try (BufferedReader br = new BufferedReader(new FileReader(f))) {
                String line;
                VirtualHost currentVH = null;
                boolean inVH = false;

                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;

                    if (line.toLowerCase().startsWith("<virtualhost")) {
                        String portStr = line.replaceAll(".*:(\\d+).*>", "$1");
                        int port = DEFAULT_HTTP_PORT;
                        try { port = Integer.parseInt(portStr); } catch (Exception ignored) {}
                        boolean ssl = (port == 443 || port == 8443);
                        currentVH = new VirtualHost("unknown", SITIO1_DIR, port, ssl);
                        inVH = true;
                        continue;
                    }
                    if (line.toLowerCase().equals("</virtualhost>")) {
                        if (currentVH != null) {
                            cfg.virtualHosts.add(currentVH);
                            System.out.println("[DLConfig] Cargado " + currentVH);
                        }
                        currentVH = null;
                        inVH = false;
                        continue;
                    }

                    String[] parts = line.split("\\s+", 2);
                    if (parts.length < 2) continue;
                    String key = parts[0].toLowerCase();
                    String val = parts[1].trim().replaceAll("\"", "");

                    if (inVH && currentVH != null) {
                        switch (key) {
                            case "servername":   currentVH.serverName  = val;  break;
                            case "serveralias":  currentVH.serverAliases = val.split("\\s+"); break;
                            case "documentroot": currentVH.documentRoot = val;  break;
                            case "errorlog":     currentVH.errorLog    = val;  break;
                            case "customlog":    currentVH.accessLog   = val.split("\\s+")[0]; break;
                            case "sslengine":    currentVH.ssl = val.equalsIgnoreCase("on"); break;
                        }
                    } else {
                        switch (key) {
                            case "servername":   cfg.serverName      = val; break;
                            case "documentroot": cfg.documentRoot    = val; break;
                            case "errorlog":     cfg.globalErrorLog  = val; break;
                            case "customlog":    cfg.globalAccessLog = val.split("\\s+")[0]; break;
                            case "keepalive":    cfg.keepAlive = val.equalsIgnoreCase("on"); break;
                            case "listen":
                                try {
                                    int p = Integer.parseInt(val);
                                    if (p == 443 || p == 8443) cfg.httpsPort = p;
                                    else cfg.httpPort = p;
                                } catch (Exception ignored) {}
                                break;
                        }
                    }
                }
            } catch (IOException e) {
                System.err.println("[DLConfig] Error leyendo DLhttpd.conf: " + e.getMessage());
            }
            return cfg;
        }
    }

    // ══════════════════════════════════════════════════════
    // AccessLogger — Combined Log Format (igual que Apache real)
    // %h %l %u %t "%r" %>s %b "%{Referer}i" "%{User-Agent}i"
    // ══════════════════════════════════════════════════════
    static class DLAccessLogger {
        private static final SimpleDateFormat SDF =
            new SimpleDateFormat("dd/MMM/yyyy:HH:mm:ss Z", Locale.ENGLISH);
        private final PrintWriter writer;

        DLAccessLogger(String path) {
            PrintWriter w;
            try {
                new File(path).getParentFile().mkdirs();
                w = new PrintWriter(new FileWriter(path, true), true);
            } catch (IOException e) {
                w = new PrintWriter(System.out, true);
            }
            writer = w;
        }

        synchronized void log(String clientIp, String method, String uri,
                              String protocol, int status, long bytes,
                              String referer, String userAgent) {
            String timestamp = SDF.format(new Date());
            String line = String.format(
                "%s - - [%s] \"%s %s %s\" %d %d \"%s\" \"%s\"",
                clientIp, timestamp, method, uri, protocol,
                status, bytes,
                referer   != null ? referer   : "-",
                userAgent != null ? userAgent : "-");
            writer.println(line);
            System.out.println("[DL-ACCESS] " + line);
        }
    }

    // ══════════════════════════════════════════════════════
    // HttpRequest — Parseo de petición HTTP/1.x
    // ══════════════════════════════════════════════════════
    static class HttpRequest {
        String method, uri, protocol;
        Map<String, String> headers = new LinkedHashMap<>();

        String getHeader(String name) { return headers.get(name.toLowerCase()); }

        static HttpRequest parse(InputStream in) throws IOException {
            StringBuilder sb = new StringBuilder();
            int prev = -1, curr;
            while ((curr = in.read()) != -1) {
                sb.append((char) curr);
                if (curr == '\n' && prev == '\n') break;
                if (sb.length() >= 4) {
                    String tail = sb.substring(sb.length() - 4);
                    if (tail.equals("\r\n\r\n")) break;
                }
                prev = curr;
            }
            String raw = sb.toString();
            if (raw.isEmpty()) return null;

            String[] lines = raw.split("\r?\n");
            if (lines.length == 0) return null;

            String[] requestLine = lines[0].trim().split("\\s+");
            if (requestLine.length < 2) return null;

            HttpRequest req = new HttpRequest();
            req.method   = requestLine[0].toUpperCase();
            req.uri      = requestLine.length > 1 ? requestLine[1] : "/";
            req.protocol = requestLine.length > 2 ? requestLine[2] : "HTTP/1.0";

            for (int i = 1; i < lines.length; i++) {
                String l = lines[i].trim();
                int colon = l.indexOf(':');
                if (colon > 0) {
                    req.headers.put(
                        l.substring(0, colon).trim().toLowerCase(),
                        l.substring(colon + 1).trim()
                    );
                }
            }
            return req;
        }
    }

    // ══════════════════════════════════════════════════════
    // HttpResponse — Construcción y escritura de respuesta
    // ══════════════════════════════════════════════════════
    static class HttpResponse {
        int statusCode;
        String statusText;
        Map<String, String> headers;
        byte[] body;
        long bodyLength;

        HttpResponse(int code, String text, Map<String, String> headers, byte[] body) {
            this.statusCode = code;
            this.statusText = text;
            this.headers    = headers;
            this.body       = body;
            this.bodyLength = (body != null) ? body.length : 0;
        }

        static HttpResponse error(int code, String text, String html) {
            byte[] body = html.getBytes();
            Map<String, String> h = new LinkedHashMap<>();
            h.put("Content-Type",   "text/html; charset=UTF-8");
            h.put("Content-Length", String.valueOf(body.length));
            h.put("Server",         "DLApacheServer/1.0 (Simulator)");
            h.put("Connection",     "close");
            return new HttpResponse(code, text, h, body);
        }

        static HttpResponse redirect(String location) {
            Map<String, String> h = new LinkedHashMap<>();
            h.put("Location",       location);
            h.put("Content-Length", "0");
            h.put("Server",         "DLApacheServer/1.0 (Simulator)");
            h.put("Connection",     "close");
            return new HttpResponse(301, "Moved Permanently", h, new byte[0]);
        }

        void writeTo(OutputStream out) throws IOException {
            out.write(("HTTP/1.1 " + statusCode + " " + statusText + "\r\n").getBytes());
            String date = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.ENGLISH)
                .format(new Date());
            out.write(("Date: " + date + "\r\n").getBytes());
            for (Map.Entry<String, String> e : headers.entrySet()) {
                out.write((e.getKey() + ": " + e.getValue() + "\r\n").getBytes());
            }
            out.write("\r\n".getBytes()); // línea en blanco → fin de cabeceras
            if (body != null && body.length > 0) out.write(body);
        }
    }

    // ══════════════════════════════════════════════════════
    // DLConnectionHandler — Maneja una conexión HTTP
    // Simula ap_process_connection() de Apache
    // ══════════════════════════════════════════════════════
    static class DLConnectionHandler implements Runnable {
        private final Socket       clientSocket;
        private final ServerConfig config;
        private final DLAccessLogger accessLogger;
        private final boolean      isHttps;

        DLConnectionHandler(Socket socket, ServerConfig config,
                            DLAccessLogger logger, boolean isHttps) {
            this.clientSocket  = socket;
            this.config        = config;
            this.accessLogger  = logger;
            this.isHttps       = isHttps;
        }

        @Override
        public void run() {
            String clientIp = clientSocket.getInetAddress().getHostAddress();
            try {
                clientSocket.setSoTimeout(KEEP_ALIVE_TIMEOUT_MS);
                boolean keepAlive = true;

                // Keep-Alive: reutilizamos el socket para múltiples peticiones
                // (equivale a ap_run_process_connection con persistent connections)
                while (keepAlive) {
                    InputStream  in;
                    OutputStream out;
                    try {
                        in  = clientSocket.getInputStream();
                        out = clientSocket.getOutputStream();
                    } catch (SocketException e) { break; }

                    HttpRequest request;
                    try {
                        request = HttpRequest.parse(in);
                    } catch (SocketTimeoutException e) {
                        break; // keep-alive timeout → cerrar limpiamente
                    } catch (IOException e) { break; }
                    if (request == null) break;

                    // Resolver VirtualHost por cabecera Host:
                    String      hostHeader = request.getHeader("host");
                    VirtualHost vhost      = resolveVirtualHost(hostHeader);

                    // Procesar y responder
                    HttpResponse response = processRequest(request, vhost);
                    response.writeTo(out);
                    out.flush();

                    // Log de acceso (Combined Log Format)
                    accessLogger.log(
                        clientIp,
                        request.method, request.uri, request.protocol,
                        response.statusCode, response.bodyLength,
                        request.getHeader("referer"),
                        request.getHeader("user-agent")
                    );

                    // Decidir si mantener la conexión abierta
                    String connHeader = request.getHeader("connection");
                    keepAlive = config.keepAlive
                        && (connHeader == null || !connHeader.equalsIgnoreCase("close"))
                        && request.protocol.equals("HTTP/1.1");
                }
            } catch (Exception e) {
                System.err.println("[DL-ERROR] Conexión " + clientIp + ": " + e.getMessage());
            } finally {
                try { clientSocket.close(); } catch (IOException ignored) {}
            }
        }

        private VirtualHost resolveVirtualHost(String hostHeader) {
            for (VirtualHost vh : config.virtualHosts) {
                if (vh.matches(hostHeader)) return vh;
            }
            // Fallback: primer VirtualHost del mismo tipo (HTTP o HTTPS)
            for (VirtualHost vh : config.virtualHosts) {
                if (!isHttps && !vh.ssl) return vh;
                if (isHttps  && vh.ssl)  return vh;
            }
            return new VirtualHost(config.serverName, config.documentRoot,
                isHttps ? config.httpsPort : config.httpPort, isHttps);
        }

        private HttpResponse processRequest(HttpRequest req, VirtualHost vhost) {
            if (!req.method.equals("GET") && !req.method.equals("HEAD")) {
                return HttpResponse.error(405, "Method Not Allowed",
                    "<h1>405 Method Not Allowed</h1>");
            }

            // Redirección HTTP → HTTPS
            if (!isHttps && vhost.redirectToHttps) {
                return HttpResponse.redirect("https://" + vhost.serverName + req.uri);
            }

            // Resolver fichero en disco
            String sanitized = req.uri.split("\\?")[0]
                .replaceAll("\\.\\.", "").replaceAll("//", "/");
            if (sanitized.endsWith("/")) sanitized += "index.html";

            File file = new File(vhost.documentRoot + sanitized);

            if (!file.exists() || !file.isFile()) {
                return HttpResponse.error(404, "Not Found",
                    "<!DOCTYPE html><html><head><title>404 — DLApacheServer</title></head><body>"
                    + "<h1>404 Not Found</h1>"
                    + "<p>El recurso <code>" + sanitized + "</code> no existe.</p>"
                    + "<p><small>Buscado en: <code>" + file.getAbsolutePath() + "</code></small></p>"
                    + "<hr><em>DLApacheServer.java — Simulador Apache</em></body></html>");
            }

            try {
                byte[] body = Files.readAllBytes(file.toPath());
                String ext  = getExtension(file.getName());
                String mime = MIME_TYPES.getOrDefault(ext, "application/octet-stream");

                Map<String, String> headers = new LinkedHashMap<>();
                headers.put("Content-Type",   mime);
                headers.put("Content-Length", String.valueOf(body.length));
                headers.put("Last-Modified",
                    new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.ENGLISH)
                        .format(new Date(file.lastModified())));
                if (isHttps) {
                    headers.put("Strict-Transport-Security", "max-age=63072000");
                }
                headers.put("X-Frame-Options",       "DENY");
                headers.put("X-Content-Type-Options", "nosniff");
                headers.put("Server", "DLApacheServer/1.0 (Simulator)");

                return new HttpResponse(200, "OK", headers,
                    req.method.equals("HEAD") ? new byte[0] : body);

            } catch (IOException e) {
                return HttpResponse.error(500, "Internal Server Error",
                    "<h1>500 Internal Server Error</h1><p>" + e.getMessage() + "</p>");
            }
        }

        private String getExtension(String filename) {
            int dot = filename.lastIndexOf('.');
            return (dot >= 0) ? filename.substring(dot + 1).toLowerCase() : "";
        }
    }

    // ══════════════════════════════════════════════════════
    // DLListenerThread — Hilo que escucha en un puerto
    // Equivalente a server/listen.c → make_sock() en Apache real
    // ══════════════════════════════════════════════════════
    static class DLListenerThread extends Thread {
        private final int           port;
        private final boolean       isHttps;
        private final ServerConfig  config;
        private final DLAccessLogger logger;
        private final ExecutorService pool;
        private volatile boolean    running = true;

        DLListenerThread(int port, boolean isHttps, ServerConfig config,
                         DLAccessLogger logger, ExecutorService pool) {
            this.port    = port;
            this.isHttps = isHttps;
            this.config  = config;
            this.logger  = logger;
            this.pool    = pool;
            setName("DL-listener-" + (isHttps ? "https" : "http") + "-" + port);
            setDaemon(true);
        }

        @Override
        public void run() {
            try (ServerSocket serverSocket = isHttps ? crearSSLSocket() : new ServerSocket()) {
                if (!isHttps) {
                    serverSocket.setReuseAddress(true);
                    serverSocket.bind(new InetSocketAddress(port));
                }

                System.out.printf("[%s] Escuchando en puerto %d (%s)%n",
                    getName(), port, isHttps ? "HTTPS real (SSLServerSocket)" : "HTTP");

                while (running) {
                    try {
                        Socket clientSocket = serverSocket.accept();
                        pool.submit(new DLConnectionHandler(clientSocket, config, logger, isHttps));
                    } catch (SocketException e) {
                        if (running) System.err.println("[DL-ERROR] accept(): " + e.getMessage());
                    }
                }
            } catch (IOException e) {
                System.err.println("[DL-FATAL] No se puede escuchar en puerto " + port + ": " + e.getMessage());
            }
        }

        private ServerSocket crearSSLSocket() throws IOException {
            try {
                String keystorePath = "ssl/keystore.jks";
                String keystorePass = "changeit";

                java.security.KeyStore ks = java.security.KeyStore.getInstance("JKS");
                try (java.io.FileInputStream fis = new java.io.FileInputStream(keystorePath)) {
                    ks.load(fis, keystorePass.toCharArray());
                }

                javax.net.ssl.KeyManagerFactory kmf =
                    javax.net.ssl.KeyManagerFactory.getInstance("SunX509");
                kmf.init(ks, keystorePass.toCharArray());

                javax.net.ssl.SSLContext ctx = javax.net.ssl.SSLContext.getInstance("TLS");
                ctx.init(kmf.getKeyManagers(), null, null);

                javax.net.ssl.SSLServerSocket sslSocket =
                    (javax.net.ssl.SSLServerSocket)
                    ctx.getServerSocketFactory().createServerSocket();
                sslSocket.setReuseAddress(true);
                sslSocket.bind(new InetSocketAddress(port));
                System.out.println("[SSL] Keystore cargado: " + keystorePath);
                return sslSocket;
            } catch (Exception e) {
                throw new IOException("Error iniciando SSL en puerto " + port + ": " + e.getMessage(), e);
            }
        }

        public void shutdown() { running = false; }
    }

    // ══════════════════════════════════════════════════════
    // MAIN
    // ══════════════════════════════════════════════════════
    public static void main(String[] args) throws Exception {
        System.out.println("╔══════════════════════════════════════════════╗");
        System.out.println("║    DLApacheServer.java — Simulador Apache    ║");
        System.out.println("║    Alumno: DL                                ║");
        System.out.println("╚══════════════════════════════════════════════╝");

        // Cargar configuración desde DLhttpd.conf (o por defecto)
        String confPath = (args.length > 0) ? args[0]
                        : "05-DL-apache-completo/config/DLhttpd.conf";
        ServerConfig config = ServerConfig.load(confPath);

        // VirtualHosts de ejemplo si no hay conf o está vacío
        if (config.virtualHosts.isEmpty()) {
            VirtualHost vh1 = new VirtualHost("www.sitio1.local", SITIO1_DIR, config.httpPort, false);
            vh1.serverAliases    = new String[]{"sitio1.local"};
            vh1.redirectToHttps  = false;
            config.virtualHosts.add(vh1);

            VirtualHost vh2 = new VirtualHost("www.sitio2.local", SITIO2_DIR, config.httpPort, false);
            config.virtualHosts.add(vh2);

            VirtualHost vh3 = new VirtualHost("www.sitio1.local", SITIO1_DIR, config.httpsPort, true);
            config.virtualHosts.add(vh3);
        }

        // Crear directorio de logs si no existe
        new File(LOGS_DIR).mkdirs();
        DLAccessLogger logger = new DLAccessLogger(config.globalAccessLog);

        // Thread pool → simula MPM Worker/Event
        // En Apache real: server/mpm/worker/worker.c y server/mpm/event/event.c
        ExecutorService pool = new ThreadPoolExecutor(
            5, THREAD_POOL_SIZE, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(200),
            r -> {
                Thread t = new Thread(r, "DL-worker-" + System.nanoTime());
                t.setDaemon(true);
                return t;
            });

        // Iniciar listeners en HTTP y HTTPS
        // En Apache real: server/listen.c → ap_open_listeners() → make_sock()
        DLListenerThread httpListener  = new DLListenerThread(config.httpPort,  false, config, logger, pool);
        DLListenerThread httpsListener = new DLListenerThread(config.httpsPort, true,  config, logger, pool);

        httpListener.start();
        httpsListener.start();

        System.out.println();
        System.out.println("Configuración cargada:");
        System.out.println("  ServerName   : " + config.serverName);
        System.out.println("  HTTP  port   : " + config.httpPort);
        System.out.println("  HTTPS port   : " + config.httpsPort);
        System.out.println("  VirtualHosts : " + config.virtualHosts.size());
        System.out.println("  Thread pool  : " + THREAD_POOL_SIZE);
        System.out.println();
        System.out.println("Prueba con curl:");
        System.out.println("  curl -H \"Host: www.sitio1.local\" http://localhost:" + config.httpPort + "/");
        System.out.println("  curl -H \"Host: www.sitio2.local\" http://localhost:" + config.httpPort + "/");
        System.out.println();
        System.out.println("O añade en /etc/hosts (o C:\\Windows\\System32\\drivers\\etc\\hosts):");
        System.out.println("  127.0.0.1  www.sitio1.local");
        System.out.println("  127.0.0.1  www.sitio2.local");
        System.out.println("Y abre el navegador en http://www.sitio1.local:" + config.httpPort);
        System.out.println();
        System.out.println("Pulsa ENTER para detener el servidor...");

        // Shutdown hook — equivalente a ap_run_child_exit() en Apache
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n[DLApacheServer] Deteniendo...");
            httpListener.shutdown();
            httpsListener.shutdown();
            pool.shutdown();
            System.out.println("[DLApacheServer] Servidor detenido.");
        }));

        new BufferedReader(new InputStreamReader(System.in)).readLine();
        System.exit(0);
    }
}