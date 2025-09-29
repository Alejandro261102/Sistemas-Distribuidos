import java.io.*;
import java.net.*;
import javax.net.ssl.*;

public class AdministradorTraficoSSL {

    // Archivo de Keystore a crear en la MV-1
    private static final String KEYSTORE_FILE = "keystore_servidor.jks"; 
    private static final String KEYSTORE_PASSWORD = "password"; // Reemplaza con tu contraseña real

    public static void main(String[] args) {
        if (args.length != 5) {
            System.err.println("Uso: java AdministradorTraficoSSL <proxy_port> <ip_serv1> <port_serv1> <ip_serv2> <port_serv2>");
            System.exit(1);
        }

        // El puerto donde escuchará el programa (8443)
        int proxyPort = Integer.parseInt(args[0]); 
        String ipServ1 = args[1];
        int portServ1 = Integer.parseInt(args[2]);
        String ipServ2 = args[3];
        int portServ2 = Integer.parseInt(args[4]);
        
        // Configuración para SSL
        System.setProperty("javax.net.ssl.keyStore", KEYSTORE_FILE);
        System.setProperty("javax.net.ssl.keyStorePassword", KEYSTORE_PASSWORD);

        try {
            // Obtener el contexto SSL/TLS
            SSLServerSocketFactory sslFactory = (SSLServerSocketFactory) SSLServerSocketFactory.getDefault();
            // Usar SSLServerSocket en lugar de ServerSocket
            SSLServerSocket serverSocket = (SSLServerSocket) sslFactory.createServerSocket(proxyPort);
            
            System.out.println("Proxy SSL escuchando en puerto: " + proxyPort);
            System.out.println("Servidor 1: " + ipServ1 + ":" + portServ1);
            System.out.println("Servidor 2: " + ipServ2 + ":" + portServ2);

            while (true) {
                SSLSocket clientSocket = (SSLSocket) serverSocket.accept();
                // Utiliza la misma lógica de Worker, pero el socket de entrada/salida es seguro
                new Thread(new ProxyWorker(clientSocket, ipServ1, portServ1, ipServ2, portServ2)).start();
            }
        } catch (IOException e) {
            System.err.println("Error en el Administrador de Tráfico SSL: " + e.getMessage());
        }
    }
}
// NOTA: La clase ProxyWorker (ya definida arriba) se reutiliza aquí.