package pc.gateway.jaxrs;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.ws.rs.Consumes;
import javax.ws.rs.GET;
import javax.ws.rs.PUT;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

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

/**
 * Recurso JAX-RS de las estaciones: la misma API orientada a recursos que
 * {@code RestHandler}, pero implementada con anotaciones JAX-RS sobre Jersey.
 * <p>
 * El enrutado, la comprobación del método HTTP (405) y del tipo de contenido (415)
 * los hace Jersey a partir de las anotaciones, sin código propio.
 */
@Path("estaciones")
@Produces(MediaType.APPLICATION_JSON + ";charset=UTF-8")
public class StationsResource {
	
	/** Serializador JSON con formato legible. */
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	
	/** Almacén de los últimos valores de las estaciones. */
	private final LatestValuesStore store;
	
	/** Servicio que envía los controles a los servidores. */
	private final ControlService control;
	
	/**
	 * Crea el recurso.
	 *
	 * @param store   almacén de últimos valores
	 * @param control servicio de control de los servidores
	 */
	public StationsResource(LatestValuesStore store, ControlService control) {
		this.store = store;
		this.control = control;
	}
	
	/**
	 * {@code GET /jaxrs/estaciones}: últimos datos de todas las estaciones.
	 *
	 * @return respuesta 200 con los datos
	 */
	@GET
	public Response getAll() {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("timestamp", System.currentTimeMillis());
		body.put("stations", store.getAll());
		
		return Response.ok(GSON.toJson(body)).build();
	}
	
	/**
	 * {@code GET /jaxrs/estaciones/N}: últimos datos de una estación.
	 *
	 * @param id id de la estación
	 * @return 200 con los datos, 400 si el id no es un número o 404 si no hay datos
	 */
	@GET
	@Path("{id}")
	public Response getOne(@PathParam("id") String id) {
		try {
			int serverId = parseId(id);
			DistributionMessage msg = store.get(serverId);
			
			if (msg == null) {
				return error(Response.Status.NOT_FOUND, "No data received yet from server " + serverId);
			}
			
			return Response.ok(GSON.toJson(msg)).build();
		
		} catch (IllegalArgumentException e) {
			return error(Response.Status.BAD_REQUEST, e.getMessage());
		}
	}
	
	/**
	 * {@code PUT /jaxrs/estaciones/N}: cambia parámetros de una estación. El cuerpo
	 * es un objeto JSON, por ejemplo {@code {"freq": 2}}.
	 *
	 * @param id   id de la estación
	 * @param body cuerpo JSON de la petición
	 * @return 200 con la respuesta del servidor, 400 si la petición no es válida
	 *         o 504 si el servidor no responde
	 */
	@PUT
	@Path("{id}")
	@Consumes(MediaType.APPLICATION_JSON)
	public Response update(@PathParam("id") String id, String body) {
		try {
			int serverId = parseId(id);
			Map<String, String> params = parseParams(body);
			ControlResponse response = control.execute(serverId, params);
			
			Map<String, Object> result = new LinkedHashMap<>();
			result.put("server", serverId);
			result.put("request", params);
			result.put("response", response);
			
			return Response.ok(GSON.toJson(result)).build();
			
		} catch (IllegalArgumentException e) {
			return error(Response.Status.BAD_REQUEST, e.getMessage());
			
		} catch (IllegalStateException e) {
			return error(Response.Status.GATEWAY_TIMEOUT, e.getMessage());
		}
	}
	
	/**
	 * Convierte el id de la URL en un número.
	 *
	 * @param id texto de la URL
	 * @return id de servidor
	 * @throws IllegalArgumentException si no es un número
	 */
	private static int parseId(String id) {
		try {
			return Integer.parseInt(id.trim());
			
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("Station id must be a number: " + id);
		}
	}
	
	/**
	 * Convierte el cuerpo JSON en parámetros de texto para el {@link ControlService}.
	 *
	 * @param body cuerpo de la petición
	 * @return parámetros del control
	 * @throws IllegalArgumentException si el cuerpo falta o no es un objeto JSON
	 */
	private static Map<String, String> parseParams(String body) {
		if (body == null || body.trim().isEmpty()) {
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
	 * Crea una respuesta de error con un cuerpo JSON {@code {"status": ..., "error": ...}}.
	 *
	 * @param status  código de estado
	 * @param message descripción del error
	 * @return la respuesta de error
	 */
	private static Response error(Response.Status status, String message) {
		JsonObject body = new JsonObject();
		body.addProperty("status", status.getStatusCode());
		body.addProperty("error", message);
		
		return Response.status(status).entity(GSON.toJson(body)).build();
	}
}
