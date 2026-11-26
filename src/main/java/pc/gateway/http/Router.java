package pc.gateway.http;

import pc.gateway.GatewayConfig;
import pc.gateway.LatestValuesStore;

/**
 * Decide qué respuesta corresponde a cada petición según su ruta.
 * <p>
 * Atiende la página índice y la de datos. La API REST se añadirá después.
 * Por HTTP/HTTPS el acceso es de solo lectura, por lo que solo se admite GET.
 */
public class Router {
	
	/** Almacén de los últimos valores de las estaciones. */
	private final LatestValuesStore store;
	
	/** Configuración de la pasarela, usada en la página índice. */
	private final GatewayConfig config;
	
	/**
	 * Crea el enrutador.
	 *
	 * @param store  almacén de últimos valores
	 * @param config configuración de la pasarela
	 */
	public Router(LatestValuesStore store, GatewayConfig config) {
		this.store = store;
		this.config = config;
	}
	
	/**
	 * Genera la respuesta a una petición.
	 *
	 * @param request petición recibida
	 * @return respuesta a enviar
	 */
	public HttpResponse route(HttpRequest request) {
		if (!"GET".equals(request.getMethod())) {
			return HttpResponse.error(405, "Method Not Allowed");
		}
		
		switch (request.getPath()) {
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
