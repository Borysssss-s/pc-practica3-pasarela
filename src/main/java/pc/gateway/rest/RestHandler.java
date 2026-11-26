package pc.gateway.rest;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import pc.common.model.ControlResponse;
import pc.common.model.DistributionMessage;
import pc.gateway.ControlService;
import pc.gateway.LatestValuesStore;
import pc.gateway.http.HttpRequest;
import pc.gateway.http.HttpResponse;

/**
 * Atiende las peticiones de la API REST de la pasarela ({@code /apirest/...}).
 * <p>
 * Todas las respuestas, también las de error, son JSON. Endpoints:
 * <ul>
 * <li>{@code GET /apirest/muestra_valores}: últimos datos de todas las estaciones,
 * o de una sola con {@code ?srv=N}.</li>
 * <li>{@code GET /apirest/cambia_parametro?srv=N&...}: envía un control al servidor N
 * con uno de los parámetros {@code freq}, {@code encoding},
 * {@code variable}+{@code unit} o {@code toggle}.</li>
 * </ul>
 */
public class RestHandler {
	
	/** Prefijo de todas las rutas de la API. */
	public static final String PREFIX = "/apirest/";
	
	/** Serializador JSON con formato legible, para verlo bien en el navegador. */
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	
	/** Almacén de los últimos valores de las estaciones. */
	private final LatestValuesStore store;
	
	/** Servicio que envía los controles a los servidores. */
	private final ControlService control;
	
	/**
	 * Crea el manejador de la API REST.
	 *
	 * @param store   almacén de últimos valores
	 * @param control servicio de control de los servidores
	 */
	public RestHandler(LatestValuesStore store, ControlService control) {
		this.store = store;
		this.control = control;
	}
	
	/**
	 * Atiende una petición dirigida a la API.
	 *
	 * @param request petición recibida, cuya ruta empieza por {@link #PREFIX}
	 * @return respuesta JSON
	 */
	public HttpResponse handle(HttpRequest request) {
		if (!"GET".equals(request.getMethod())) {
			return error(405, "Method Not Allowed", "Only GET is supported");
		}
		
		String endpoint = request.getPath().substring(PREFIX.length());
		try {
			switch (endpoint) {
				case "muestra_valores":
					return showValues(request);
				case "cambia_parametro":
					return changeParameter(request);
				default:
					return error(404, "Not Found", "Unknown endpoint: " + endpoint);
			}
		} catch (IllegalArgumentException e) {
			return error(400, "Bad Request", e.getMessage());
			
		} catch (IllegalStateException e) {
			return error(504, "Gateway Timeout", e.getMessage());
		}
	}
	
	/**
	 * Devuelve los últimos datos de todas las estaciones o de la indicada en {@code srv}.
	 *
	 * @param request petición recibida
	 * @return respuesta JSON con los datos
	 * @throws IllegalArgumentException si {@code srv} no es un número
	 */
	private HttpResponse showValues(HttpRequest request) {
		String srv = request.getParameter("srv");
		
		if (srv == null) {
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("timestamp", System.currentTimeMillis());
			body.put("stations", store.getAll());
			
			return ok(GSON.toJson(body));
		}
		
		DistributionMessage msg = store.get(parseServerId(srv));
		if (msg == null) {
			return error(404, "Not Found", "No data received yet from server " + srv);
		}
		
		return ok(GSON.toJson(msg));
	}
	
	/**
	 * Envía un control al servidor indicado en {@code srv} con el resto de parámetros.
	 *
	 * @param request petición recibida
	 * @return respuesta JSON con la petición y la respuesta del servidor
	 * @throws IllegalArgumentException si falta {@code srv} o los parámetros no son válidos
	 * @throws IllegalStateException    si el servidor no responde
	 */
	private HttpResponse changeParameter(HttpRequest request) {
		String srv = request.getParameter("srv");
		if (srv == null) {
			throw new IllegalArgumentException("Missing parameter: srv");
		}
		
		int serverId = parseServerId(srv);
		
		Map<String, String> params = new HashMap<>(request.getParameters());
		params.remove("srv");
		
		ControlResponse response = control.execute(serverId, params);
		
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("server", serverId);
		body.put("request", params);
		body.put("response", response);
		
		return ok(GSON.toJson(body));
	}
	
	/**
	 * Convierte el parámetro {@code srv} en un número.
	 *
	 * @param srv valor del parámetro
	 * @return id de servidor
	 * @throws IllegalArgumentException si no es un número
	 */
	private static int parseServerId(String srv) {
		try {
			return Integer.parseInt(srv.trim());
			
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("srv must be a number: " + srv);
		}
	}
	
	/**
	 * Crea una respuesta 200 con un cuerpo JSON.
	 *
	 * @param json cuerpo de la respuesta
	 * @return la respuesta
	 */
	private static HttpResponse ok(String json) {
		return HttpResponse.json(200, "OK", json);
	}
	
	/**
	 * Crea una respuesta de error con un cuerpo JSON {@code {"status": ..., "error": ...}}.
	 *
	 * @param status  código de estado
	 * @param reason  frase asociada al código
	 * @param message descripción del error
	 * @return la respuesta de error
	 */
	private static HttpResponse error(int status, String reason, String message) {
		JsonObject body = new JsonObject();
		body.addProperty("status", status);
		body.addProperty("error", message);
		
		return HttpResponse.json(status, reason, GSON.toJson(body));
	}
}
