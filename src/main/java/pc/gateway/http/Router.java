package pc.gateway.http;

import pc.gateway.LatestValuesStore;

/**
 * Decide qué respuesta corresponde a cada petición según su ruta.
 * <p>
 * Versión provisional: solo atiende {@code /} e {@code /index.html} para probar
 * el servidor. Se completará con las páginas HTML y la API REST.
 */
public class Router {
	
	/** Almacén de los últimos valores de las estaciones. */
	private final LatestValuesStore store;
	
	/**
	 * Crea el enrutador.
	 *
	 * @param store almacén de últimos valores
	 */
	public Router(LatestValuesStore store) {
		this.store = store;
	}
	
	/**
	 * Genera la respuesta a una petición.
	 *
	 * @param request petición recibida
	 * @return respuesta a enviar
	 */
	public HttpResponse route(HttpRequest request) {
		if (!"GET".equals(request.getMethod())) {
			return HttpResponse.error(405, "Method not allowed");
		}
		
		switch (request.getPath()) {
			case "/":
			case "/index.html":
				return HttpResponse.html("<html><body><h1>Pasarela calidad del aire</h1>"
				+ "<p>Estaciones con datos: " + store.getAll().keySet() + "</p></body></html>");
			default:
				return HttpResponse.error(404, "Not Found");
		}
		
	}
}
