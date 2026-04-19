# Guía Final: Práctica de Sockets

He limpiado el espacio de trabajo eliminando archivos temporales, clases compiladas y duplicados. Ahora cada carpeta contiene **exactamente** lo que necesitas para tu entrega.

---

## 📚 Relación Teoría vs Práctica (Para tu presentación)

He alineado todo el código con los conceptos que tienes en tus apuntes:

*   **TCP (Handshake)**: En `PT7_ApacheFull`, el servidor simula el **Handshake (SYN/ACK)** en el puerto 8443.
*   **Concurrencia V2 (Hilos)**: Representa el modelo **Full-Duplex** donde el servidor crea un hilo dedicado para que la comunicación sea fluida sin bloqueos.
*   **Condición de Carrera**: En `PT3` y `PT6`, demostramos cómo el ticket incremental puede fallar sin **synchronized** o **Atomic**, tal como indica tu teoría.
*   **Apache vs Nginx**:
    *   `PT6/parte4/ApacheServer`: Muestra el modelo **I/O Bloqueante** (un hilo por cliente).
    *   `PT6/parte4/NginxServer`: Muestra el modelo **Event-Driven** usando `Selector` (asíncrono, como epoll).
*   **Sockets**: En todo el código verás `Socket = IP + Puerto`, siendo la interfaz que conecta tus procesos de Java con la red.

## 📂 Clasificación de Carpetas

| Carpeta | Contenido | Función |
| :--- | :--- | :--- |
| **PT1** | [ChatServer.java](file:///f:/DAM2/DAM2/DAM-0490/SOCKETS_PRACTICA/SOCKETS_PRACTICA/PT1/ChatServer.java), [ChatClient.java](file:///f:/DAM2/DAM2/DAM-0490/SOCKETS_PRACTICA/SOCKETS_PRACTICA/PT1/ChatClient.java) | Chat básico (Broadcast, EXIT, hilos). |
| **PT2** | [TicketServer.java](file:///f:/DAM2/DAM2/DAM-0490/SOCKETS_PRACTICA/SOCKETS_PRACTICA/PT2/TicketServer.java), [TicketServerV2.java](file:///f:/DAM2/DAM2/DAM-0490/SOCKETS_PRACTICA/SOCKETS_PRACTICA/PT2/TicketServerV2.java), [TicketClient.java](file:///f:/DAM2/DAM2/DAM-0490/SOCKETS_PRACTICA/SOCKETS_PRACTICA/PT2/TicketClient.java) | Solución 1 (Bloqueante) y Solución 2 (Hilos). |
| **PT3** | [TicketServerV3.java](file:///f:/DAM2/DAM2/DAM-0490/SOCKETS_PRACTICA/SOCKETS_PRACTICA/PT3/TicketServerV3.java), [TicketClientV3.java](file:///f:/DAM2/DAM2/DAM-0490/SOCKETS_PRACTICA/SOCKETS_PRACTICA/PT3/TicketClientV3.java) | Solución 3 (Pool de Threads). |
| **PT4** | [Activity1_ServerUnsafe.java](file:///f:/DAM2/DAM2/DAM-0490/SOCKETS_PRACTICA/SOCKETS_PRACTICA/PT4/Activity1_ServerUnsafe.java), [Activity1_Client.java](file:///f:/DAM2/DAM2/DAM-0490/SOCKETS_PRACTICA/SOCKETS_PRACTICA/PT4/Activity1_Client.java) | Simulación de colisiones/errores de concurrencia. |
| **PT5** | [Activity2_ServerSecure.java](file:///f:/DAM2/DAM2/DAM-0490/SOCKETS_PRACTICA/SOCKETS_PRACTICA/PT5/Activity2_ServerSecure.java) | Solución de seguridad con Atomic. |
| **PT6** | `parte1`, `parte2`, `parte3`, `parte4` | Soluciones finales: Sincronización, Atomic y Comparativa Web. |
| **PT7_ApacheFull** | `ApacheServer.java`, `httpd.conf`, `analisis-sockets-apache.html`, `sitio1/`, `sitio2/` | **Simulador Apache Avanzado**: Carga configuración desde `httpd.conf`, soporta múltiples VirtualHosts, Keep-Alive, Logs en formato Combined y análisis de código fuente. |

---

## 🚀 Instrucciones para la Entrega

1.  **GitHub**: Sube todas estas carpetas directamente. El espacio de trabajo está limpio y solo contiene código fuente [.java](file:///f:/DAM2/DAM2/DAM-0490/SOCKETS_PRACTICA/SOCKETS_PRACTICA/PT1/ChatClient.java).
2.  **Video**: Sigue el guion en [classification_review.md](file:///C:/Users/daniellopesp/.gemini/antigravity/brain/3c9cf06c-6632-48c5-8f07-7de7716e1cf9/classification_review.md) para explicar cada parte.
3.  **Demo en Clase**: Usa `PT1` para el chat y `PT2` para demostrar cómo Telnet bloquea el servidor en V1 pero no en V2.
4.  **Apache Simm**: Ejecuta `ApacheServer.java` en `PT7_ApacheFull` para mostrar cómo gestiona distintos dominios (`sitio1.local`, `sitio2.local`) configurados en `httpd.conf`.

---
> [!IMPORTANT]
> He eliminado todos los archivos [.class](file:///f:/DAM2/DAM2/DAM-0490/SOCKETS_PRACTICA/SOCKETS_PRACTICA/PT1/ChatClient.class) para que la entrega sea profesional. Cuando quieras probar el código, simplemente compílalo con `javac`.
