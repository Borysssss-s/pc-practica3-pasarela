package pc.gateway.rest;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import pc.common.model.ControlResponse;
import pc.common.model.DistributionMessage;
import pc.gateway.ControlService;
import pc.gateway.LatestValuesStore;
import pc.gateway.http.HttpRequest;
import pc.gateway.http.HttpResponse;

/**
 * Atiende las peticiones de la API REST de la pasarela ({@code /apirest/...}).
 * <p>
 * Todas las respuestas, también las de error, son JSON. Ofrece dos estilos de acceso:
 * <ul>
 * <li>Endpoints del enunciado, para usarlos desde el navegador:
 * {@code GET /apirest/muestra_valores[?srv=N]} y
 * {@code GET|POST /apirest/cambia_parametro?srv=N&...}.</li>
 * <li>Endpoints orientados a recursos, con el método HTTP adecuado a cada operación:
 * {@code GET /apirest/estaciones}, {@code GET /apirest/estaciones/N} y
 * {@code PUT /apirest/estaciones/N} con los parámetros en un cuerpo JSON.</li>
 * </ul>
 * Un método no permitido se responde con 405 y la cabecera {@code Allow}.
 */
public class RestHandler {
	
	/** Prefijo de todas las rutas de la API. */
	public static final String PREFIX = "/apirest/";
	
	/** Ruta del recurso de estaciones, relativa al prefijo. */
	private static final String STATIONS = "estaciones";
	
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
		String endpoint = request.getPath().substring(PREFIX.length());
		String method = request.getMethod();
		
		try {
			if (endpoint.equals("muestra_valores")) {
				return allowed(method, "GET")
						? showValues(request.getParameter("srv"))
						: methodNotAllowed("GET");
			}
			
			if (endpoint.equals("cambia_parametro")) {
				return allowed(method, "GET", "POST")
						? changeParameter(request.getParameter("srv"), queryParams(request))
						: methodNotAllowed("GET, POST");
			}
			
			if (endpoint.equals(STATIONS)) {
				return allowed(method, "GET")
						? showValues(null)
						: methodNotAllowed("GET");
			}
			
			if (endpoint.startsWith(STATIONS + "/")) {
				String id = endpoint.substring(STATIONS.length() + 1);
				switch (method) {
					case "GET":
						return showValues(id);
					case "PUT":
						return changeParameter(id, jsonBodyParams(request));
					default:
						return methodNotAllowed("GET, PUT");
				}
			}
			
			return error(404, "Not Found", "Unknown endpoint: " + endpoint);
			
		} catch (IllegalArgumentException e) {
			return error(400, "Bad Request", e.getMessage());
			
		} catch (IllegalStateException e) {
			return error(504, "Gateway Timeout", e.getMessage());
		}
	}
	
	/**
	 * Devuelve los últimos datos de todas las estaciones o de una.
	 *
	 * @param srv id de la estación, o {@code null} para todas
	 * @return respuesta JSON con los datos
	 * @throws IllegalArgumentException si el id no es un número
	 */
	private HttpResponse showValues(String srv) {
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
	 * Envía un control a una estación.
	 *
	 * @param srv    id de la estación
	 * @param params parámetros del control
	 * @return respuesta JSON con la petición y la respuesta del servidor
	 * @throws IllegalArgumentException si falta el id o los parámetros no son válidos
	 * @throws IllegalStateException    si el servidor no responde
	 */
	private HttpResponse changeParameter(String srv, Map<String, String> params) {
		if (srv == null) {
			throw new IllegalArgumentException("Missing parameter: srv");
		}
		
		int serverId = parseServerId(srv);
		
		ControlResponse response = control.execute(serverId, params);
		
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("server", serverId);
		body.put("request", params);
		body.put("response", response);
		
		return ok(GSON.toJson(body));
	}
	
	/**
	 * Parámetros de la URL (o del cuerpo de un POST de formulario), sin {@code srv}.
	 *
	 * @param request petición recibida
	 * @return parámetros del control
	 */
	private static Map<String, String> queryParams(HttpRequest request) {
		Map<String, String> params = new HashMap<>(request.getParameters());
		params.remove("srv");
	
		return params;
	}
	
	/**
	 * Parámetros de un cuerpo JSON, por ejemplo {@code {"freq": 2}}.
	 * <p>
	 * El servidor HTTP lee el cuerpo como ISO-8859-1 (un carácter por byte), así que
	 * se vuelve a decodificar como UTF-8 para respetar las tildes.
	 *
	 * @param request petición recibida
	 * @return parámetros del control
	 * @throws IllegalArgumentException si el cuerpo falta o no es un objeto JSON
	 */
	private static Map<String, String> jsonBodyParams(HttpRequest request) {
		String body = new String(request.getBody().getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
		if (body.trim().isEmpty()) {
			throw new IllegalArgumentException("Missing JSON body");
		}
		
		JsonElement element;
		try {
			element = JsonParser.parseString(body);
			
		} catch (JsonParseException e) {
			throw new IllegalArgumentException("Invalid JSON body");
		}
		
		if (!element.isJsonObject()) {
			throw new IllegalArgumentException("JSON body must be an object");
		}
		
		Map<String, String> params = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : element.getAsJsonObject().entrySet()) {
			JsonElement value = e.getValue();
			params.put(e.getKey(), value.isJsonPrimitive() ? value.getAsString() : value.toString());
		}
		
		return params;
	}
	
	/**
	 * Indica si un método está entre los permitidos.
	 *
	 * @param method  método de la petición
	 * @param allowed métodos permitidos
	 * @return {@code true} si está permitido
	 */
	private static boolean allowed(String method, String ... allowed) {
		for (String a : allowed) {
			if (a.equals(method)) {
				return true;
			}
		}
		
		return false;
	}
	
	/**
	 * Convierte el id de estación en un número.
	 *
	 * @param srv id recibido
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
	 * Crea una respuesta 405 con la cabecera {@code Allow}.
	 *
	 * @param allow métodos permitidos, separados por comas
	 * @return la respuesta de error
	 */
	private static HttpResponse methodNotAllowed(String allow) {
		HttpResponse response = error(405, "Method Not Allowed", "Allowed methods: " + allow);
		response.addHeader("Allow", allow);
		return response;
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
