import java.io.*;
import java.net.*;

public class AdministradorTrafico {

    public static void main(String[] args) {
        if (args.length != 5) {
            System.err.println("Uso: java AdministradorTrafico <proxy_port> <ip_serv1> <port_serv1> <ip_serv2> <port_serv2>");
            System.exit(1);
        }

        int proxyPort = Integer.parseInt(args[0]);
        String ipServ1 = args[1];
        int portServ1 = Integer.parseInt(args[2]);
        String ipServ2 = args[3];
        int portServ2 = Integer.parseInt(args[4]);
        
        System.out.println("Proxy escuchando en puerto: " + proxyPort);
        System.out.println("Servidor 1: " + ipServ1 + ":" + portServ1);
        System.out.println("Servidor 2: " + ipServ2 + ":" + portServ2);

        try (ServerSocket serverSocket = new ServerSocket(proxyPort)) {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                // Manejar la petición en un nuevo hilo para no bloquear el proxy
                new Thread(new ProxyWorker(clientSocket, ipServ1, portServ1, ipServ2, portServ2)).start();
            }
        } catch (IOException e) {
            System.err.println("Error en el Administrador de Tráfico (Proxy): " + e.getMessage());
        }
    }
}

class ProxyWorker implements Runnable {
    private Socket clientSocket;
    private String ipServ1, ipServ2;
    private int portServ1, portServ2;

    public ProxyWorker(Socket clientSocket, String ipServ1, int portServ1, String ipServ2, int portServ2) {
        this.clientSocket = clientSocket;
        this.ipServ1 = ipServ1;
        this.portServ1 = portServ1;
        this.ipServ2 = ipServ2;
        this.portServ2 = portServ2;
    }

    @Override
    public void run() {
        try (
            InputStream clientIn = clientSocket.getInputStream();
            OutputStream clientOut = clientSocket.getOutputStream();
        ) {
            // 1. Leer toda la petición del navegador (hasta el final de los encabezados)
            ByteArrayOutputStream requestBytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int bytesRead;
            // Leer la primera línea para encontrar la longitud de la petición si es POST/PUT, 
            // pero para GET es más simple: leer hasta el final de los encabezados (\r\n\r\n)
            
            // Lógica simple para GET/HEAD (asumimos que la petición entera cabe en el buffer inicial)
            // Lógica robusta: Leer hasta encontrar \r\n\r\n. Por simplicidad, leeremos todo lo que venga inicialmente.
            bytesRead = clientIn.read(buffer);
            if (bytesRead <= 0) return;
            requestBytes.write(buffer, 0, bytesRead);
            byte[] requestToServers = requestBytes.toByteArray();
            
            // 2. Crear y enviar la petición a Servidor-1 (Cliente-1 del proxy)
            byte[] responseServ1 = sendAndReceive(ipServ1, portServ1, requestToServers, "Servidor-1");

            // 3. Crear y enviar la petición a Servidor-2 (Cliente-2 del proxy)
            // Se ejecuta en un nuevo hilo para que no espere a Servidor-2 antes de responder al cliente
            new Thread(() -> {
                try {
                    sendAndReceive(ipServ2, portServ2, requestToServers, "Servidor-2");
                } catch (IOException e) {
                    System.err.println("Error comunicando con Servidor-2: " + e.getMessage());
                }
            }).start();
            
            // 4. Reenviar la respuesta de Servidor-1 al navegador
            if (responseServ1.length > 0) {
                clientOut.write(responseServ1);
                clientOut.flush();
            }

        } catch (IOException e) {
            System.err.println("Error en el worker del proxy: " + e.getMessage());
        } finally {
            try {
                clientSocket.close();
            } catch (IOException e) {}
        }
    }

    private byte[] sendAndReceive(String ip, int port, byte[] request, String serverName) throws IOException {
        System.out.println("Reenviando a " + serverName + " en " + ip + ":" + port);
        try (
            Socket serverSocket = new Socket(ip, port);
            OutputStream serverOut = serverSocket.getOutputStream();
            InputStream serverIn = serverSocket.getInputStream();
        ) {
            // Enviar la petición al servidor backend
            serverOut.write(request);
            serverOut.flush();

            // Leer toda la respuesta del servidor backend
            ByteArrayOutputStream responseBytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int bytesRead;
            // Bucle simple de lectura: lee hasta que el servidor cierre la conexión (HTTP 1.0) o timeout
            // Para HTTP 1.1, se debería parsear el encabezado Content-Length o Transfer-Encoding
            while ((bytesRead = serverIn.read(buffer)) != -1) {
                responseBytes.write(buffer, 0, bytesRead);
            }

            return responseBytes.toByteArray();
        }
    }
}