package pc.gateway.http;

import pc.gateway.GatewayConfig;
import pc.gateway.LatestValuesStore;
import pc.gateway.rest.RestHandler;

/**
 * Decide qué respuesta corresponde a cada petición según su ruta.
 * <p>
 * Las rutas que empiezan por {@code /apirest/} se delegan en el {@link RestHandler},
 * que responde siempre en JSON. El resto son las páginas HTML, de solo lectura,
 * por lo que solo se admite GET.
 */
public class Router {
	
	/** Almacén de los últimos valores de las estaciones. */
	private final LatestValuesStore store;
	
	/** Configuración de la pasarela, usada en la página índice. */
	private final GatewayConfig config;
	
	/** Manejador de la API REST. */
	private final RestHandler rest;
	
	/**
	 * Crea el enrutador.
	 *
	 * @param store  almacén de últimos valores
	 * @param config configuración de la pasarela
	 * @param rest   manejador de la API REST
	 */
	public Router(LatestValuesStore store, GatewayConfig config, RestHandler rest) {
		this.store = store;
		this.config = config;
		this.rest = rest;
	}
	
	/**
	 * Genera la respuesta a una petición.
	 *
	 * @param request petición recibida
	 * @return respuesta a enviar
	 */
	public HttpResponse route(HttpRequest request) {
		String path = request.getPath();
		
		if (path.startsWith(RestHandler.PREFIX)) {
			return rest.handle(request);
		}
		
		if (!"GET".equals(request.getMethod())) {
			return HttpResponse.error(405, "Method Not Allowed");
		}
		
		switch (path) {
			case "/":
			case "/index.html":
				return HttpResponse.html(HtmlPages.index(config));
			case "/mostrar_datos.html":
				return HttpResponse.html(HtmlPages.data(store));
			default:
				return HttpResponse.error(404, "Not Found");
		}
		
	}
}
