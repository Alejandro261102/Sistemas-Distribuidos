import java.io.*;
import java.net.*;
import java.util.Date;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class ServidorHTTP {

    private static final String FILE_PATH = "index.html";

    public static void main(String[] args) throws IOException {
        // El servidor escuchará en el puerto 8080 en las máquinas backend
        int port = 8080;
        ServerSocket serverSocket = new ServerSocket(port);
        System.out.println("Servidor HTTP escuchando en el puerto " + port);

        while (true) {
            Socket clientSocket = serverSocket.accept();
            // Manejar cada conexión en un hilo
            new Thread(() -> handleRequest(clientSocket)).start();
        }
    }

    private static void handleRequest(Socket clientSocket) {
        try (
            BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
            OutputStream out = clientSocket.getOutputStream();
        ) {
            String requestLine = in.readLine();
            if (requestLine == null) return;
            System.out.println("Recibido: " + requestLine);
            
            // Ejemplo simple de parsing de la línea de petición
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) return;
            String method = parts[0];
            String resource = parts[1];

            if ("GET".equals(method)) {
                if (resource.startsWith("/suma")) {
                    handleSuma(resource, out);
                } else if (resource.equals("/index.html") || resource.equals("/")) {
                    handleFile(in, out);
                } else {
                    sendNotFound(out);
                }
            } else {
                sendNotImplemented(out);
            }

        } catch (IOException e) {
            System.err.println("Error en la conexión con el cliente: " + e.getMessage());
        }
    }

    // --- 1. Implementar el uso de la cache (Last-Modified / If-Modified-Since) ---
    private static void handleFile(BufferedReader in, OutputStream out) throws IOException {
        File file = new File(FILE_PATH);
        if (!file.exists()) {
            sendNotFound(out);
            return;
        }

        long lastModifiedTime = file.lastModified();
        Date lastModified = new Date(lastModifiedTime);
        
        // Formato requerido para encabezados HTTP (RFC 1123)
        // Ejemplo: "Sat, 27 Sep 2025 21:52:17 GMT"
        String lastModifiedHeader = new java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z").format(lastModified);

        // Buscar el encabezado If-Modified-Since en la petición del navegador
        String line;
        String ifModifiedSince = null;
        while (!(line = in.readLine()).isEmpty()) {
            if (line.startsWith("If-Modified-Since:")) {
                ifModifiedSince = line.substring("If-Modified-Since:".length()).trim();
            }
            // Consumir el resto de los encabezados
        }

        if (ifModifiedSince != null) {
            try {
                // Intentar parsear la fecha enviada por el navegador
                Date clientDate = new java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z").parse(ifModifiedSince);
                
                // Comparar: Si el archivo no ha cambiado desde la fecha del cliente, enviar 304 Not Modified
                if (lastModifiedTime <= clientDate.getTime() + 1000) { // +1000ms para manejar posibles errores de redondeo
                    sendNotModified(out);
                    return;
                }
            } catch (Exception e) {
                // Si la fecha es inválida, ignoramos el encabezado y enviamos el archivo
            }
        }
        
        // --- 2. Implementar la funcionalidad de servidor web ---
        // Si no hay If-Modified-Since o si el archivo es más nuevo: enviar el archivo
        Path path = Paths.get(FILE_PATH);
        byte[] fileContent = Files.readAllBytes(path);

        // Enviar encabezados HTTP 200 OK
        out.write("HTTP/1.1 200 OK\r\n".getBytes());
        out.write(("Content-Type: text/html\r\n").getBytes()); // Mime type "text/html"
        out.write(("Content-Length: " + fileContent.length + "\r\n").getBytes());
        out.write(("Last-Modified: " + lastModifiedHeader + "\r\n").getBytes()); // Encabezado Last-Modified
        out.write("\r\n".getBytes());
        
        // Enviar el contenido del archivo
        out.write(fileContent);
        out.flush();
    }

    private static void handleSuma(String resource, OutputStream out) throws IOException {
        // Implementación básica del servicio "suma" (a?a=1&b=2&c=3)
        int result = 0;
        try {
            String params = resource.substring(resource.indexOf('?') + 1);
            String[] pairs = params.split("&");
            for (String pair : pairs) {
                String[] keyValue = pair.split("=");
                if (keyValue.length == 2) {
                    result += Integer.parseInt(keyValue[1]);
                }
            }
        } catch (Exception e) {
            result = 0; // Error de parsing
        }

        String response = String.valueOf(result);

        // Enviar encabezados HTTP 200 OK para el servicio web
        out.write("HTTP/1.1 200 OK\r\n".getBytes());
        out.write(("Content-Type: text/plain\r\n").getBytes());
        out.write(("Content-Length: " + response.length() + "\r\n").getBytes());
        out.write("\r\n".getBytes());
        out.write(response.getBytes());
        out.flush();
    }

    private static void sendNotModified(OutputStream out) throws IOException {
        out.write("HTTP/1.1 304 Not Modified\r\n".getBytes());
        out.write("\r\n".getBytes());
        out.flush();
    }

    private static void sendNotFound(OutputStream out) throws IOException {
        out.write("HTTP/1.1 404 Not Found\r\n".getBytes());
        out.write("Content-Type: text/plain\r\n".getBytes());
        out.write("Content-Length: 10\r\n".getBytes());
        out.write("\r\n".getBytes());
        out.write("No existe.".getBytes());
        out.flush();
    }
    
    private static void sendNotImplemented(OutputStream out) throws IOException {
        out.write("HTTP/1.1 501 Not Implemented\r\n".getBytes());
        out.write("\r\n".getBytes());
        out.flush();
    }
}