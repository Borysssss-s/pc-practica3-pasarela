package pc.gateway.http;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Atiende una conexión HTTP o HTTPS: lee la petición, obtiene la respuesta del
 * {@link Router}, la envía y cierra el socket.
 * <p>
 * Cada conexión se atiende en su propio hilo. Adaptado del método
 * {@code serverHttp} del servidor de la práctica 1.
 */
public class ConnectionHandler implements Runnable {
	
	private static final Logger LOGGER = Logger.getLogger(ConnectionHandler.class.getName());
	
	/** Tiempo máximo de espera de datos del cliente, en milisegundos. */
	private static final int TIMEOUT_MS = 10000;
	
	/** Socket de la conexión aceptada. */
	private final Socket socket;
	
	/** Enrutador que genera la respuesta a cada petición. */
	private final Router router;
	
	/**
	 * Crea el manejador de una conexión.
	 *
	 * @param socket socket de la conexión aceptada
	 * @param router enrutador que genera las respuestas
	 */
	public ConnectionHandler(Socket socket, Router router) {
		this.socket = socket;
		this.router = router;
	}
	
	/**
	 * Lee la petición, la atiende y envía la respuesta.
	 * <p>
	 * Una petición mal formada se responde con 400 y un fallo inesperado al
	 * generar la respuesta con 500. En todos los casos el socket se cierra al terminar.
	 */
	@Override
	public void run() {
		try {
			socket.setSoTimeout(TIMEOUT_MS);
			BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.ISO_8859_1));
			
			HttpResponse response;
			
			try {
				HttpRequest request = HttpRequest.read(in);
				if (request == null) {
					return;
				}
				
				LOGGER.info("[HTTP] " + request.getMethod() + " " + request.getTarget());
				response = router.route(request);
				
			} catch (IllegalArgumentException e) {
				response = HttpResponse.error(400, "Bad Request");
				
			} catch (RuntimeException e) {
				LOGGER.log(Level.WARNING, "Error handling request", e);
				response = HttpResponse.error(500, "Internal Server Error");
			}
			
			response.send(socket.getOutputStream());
			
		} catch (IOException e) {
			LOGGER.fine("Connection closed with error: " + e.getMessage());
		
		} finally {
			try {
				socket.close();
				
			} catch (IOException e) {
				// Se ignora: la conexión ya ha terminado
			}
		}
	}
}
