package pc.gateway.http;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.logging.Logger;

/**
 * Hilo de la pasarela que acepta conexiones HTTP y atiende cada una en un hilo nuevo.
 * <p>
 * Adaptado de los métodos {@code instanceServerHttp} y {@code aceptar} del
 * servidor de la práctica 1. {@link HttpsGateway} lo extiende cambiando solo la
 * creación del socket.
 */
public class HttpGateway extends Thread {
	
	private static final Logger LOGGER = Logger.getLogger(HttpGateway.class.getName());
	
	/** Puerto de escucha. */
	protected final int port;
	
	/** Enrutador compartido por todas las conexiones. */
	private final Router router;
	
	/** Socket de escucha; se guarda para poder cerrarlo desde otro hilo. */
	private volatile ServerSocket serverSocket;
	
	/**
	 * Crea la pasarela HTTP.
	 *
	 * @param port   puerto de escucha
	 * @param router enrutador que genera las respuestas
	 */
	public HttpGateway(int port, Router router) {
		this.port = port;
		this.router = router;
		setName(getProtocol() + "-" + port);
	}
	
	/**
	 * Crea el socket de escucha. Las subclases lo redefinen para usar otro tipo de socket.
	 *
	 * @return socket de escucha enlazado al puerto
	 * @throws Exception si no se puede crear el socket
	 */
	protected ServerSocket createServerSocket() throws Exception {
		return new ServerSocket(port);
	}
	
	/**
	 * Nombre del protocolo, usado en los mensajes de registro.
	 *
	 * @return "HTTP"
	 */
	protected String getProtocol() {
		return "HTTP";
	}
	
	/**
	 * Abre el socket y acepta conexiones hasta que se cierra con {@link #shutdown()}.
	 */
	@Override
	public void run() {
		try {
			serverSocket = createServerSocket();
			LOGGER.info("[" + getProtocol() + "] Listening on port " + port);
			
			while (!serverSocket.isClosed()) {
				try {
					Socket client = serverSocket.accept();
					Thread t = new Thread(new ConnectionHandler(client, router));
					t.setDaemon(true);
					t.start();
					
				} catch (IOException e) {
					if (!serverSocket.isClosed()) {
						LOGGER.warning("[" + getProtocol() + "] Error in accept: " + e.getMessage());
					}
				}
			}
		} catch (Exception e) {
			LOGGER.severe("[" + getProtocol() + "] Could not start on port " + port + ": " + e.getMessage());
		}
	}
	
	/**
	 * Cierra el socket de escucha, lo que termina el bucle de aceptación.
	 */
	public void shutdown() {
		try {
			if (serverSocket != null) {
				serverSocket.close();
			}
		} catch (IOException e) {
			// Se ignora: la pasarela se está cerrando
		}
	}
}
