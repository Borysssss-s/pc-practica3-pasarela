package pc.gateway.jaxrs;

import java.net.URI;
import java.util.logging.Logger;

import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.server.ServerProperties;

import pc.gateway.ControlService;
import pc.gateway.LatestValuesStore;

/**
 * Servicio web JAX-RS de la pasarela, en un puerto distinto al del servidor HTTP propio.
 * <p>
 * Usa Jersey sobre el servidor HTTP Grizzly integrado, que atiende las peticiones
 * en sus propios hilos. Publica el recurso {@link StationsResource} bajo {@code /jaxrs/}.
 */
public class JerseyGateway {
	
	private static final Logger LOGGER = Logger.getLogger(JerseyGateway.class.getName());
	
	/** Dirección base del servicio. */
	private final URI baseUri;
	
	/** Configuración de Jersey con los recursos publicados. */
	private final ResourceConfig resources;
	
	/** Servidor Grizzly; es {@code null} hasta que se llama a {@link #start()}. */
	private HttpServer server;
	
	/**
	 * Crea el servicio JAX-RS.
	 *
	 * @param port    puerto de escucha
	 * @param store   almacén de últimos valores
	 * @param control servicio de control de los servidores
	 */
	public JerseyGateway(int port, LatestValuesStore store, ControlService control) {
		this.baseUri = URI.create("http://localhost:" + port + "/jaxrs/");
		this.resources = new ResourceConfig()
				.register(new StationsResource(store, control))
				.property(ServerProperties.WADL_FEATURE_DISABLE, true);
	}
	
	/**
	 * Arranca el servidor. Si no puede arrancar, por ejemplo porque el puerto está
	 * ocupado, se registra un aviso y el resto de la pasarela sigue funcionando.
	 */
	public void start() {
		try {
			server = GrizzlyHttpServerFactory.createHttpServer(baseUri, resources);
			LOGGER.info("[JAX-RS] Listening on " + baseUri);
			
		} catch (RuntimeException e) {
			LOGGER.warning("[JAX-RS] Could not start on " + baseUri + ": " + e.getMessage());
		}
	}
	
	/**
	 * Detiene el servidor.
	 */
	public void stop() {
		if (server != null) {
			server.shutdownNow();
		}
	}
}
