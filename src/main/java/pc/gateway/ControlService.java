package pc.gateway;

import java.util.HashMap;
import java.util.Map;

import pc.client.ControlSender;
import pc.common.model.ControlResponse;
import pc.common.model.enums.ControlType;
import pc.common.model.enums.EncodingType;

/**
 *  Servicio común para enviar mensajes de control a los servidores desde
 *  los accesos remotos de la pasarela (REST y MQTT).
 *  <p>
 *  Valida el servidor de destino y los parámetros antes de enviar, de forma que
 *  una petición mal formada no llega a la red. Los envíos se hacen de uno en uno
 *  porque cada control puede tardar hasta que se agoten los reintentos.
 */
public class ControlService {
	
	/** Identificador mínimo de servidor. */
	private static final int MIN_SERVER_ID = 1;
	
	/** Identificador máximo de servidor. */
	private static final int MAX_SERVER_ID = 3;
	
	/** Emisor de controles con reintentos, reutilizado de la práctica 2. */
	private final ControlSender sender;
	
	/** Dirección de los servidores. */
	private final String serversHost;
	
	/** Puerto de control del servidor 1; el del servidor N es esta base más N - 1. */
	private final int basePort;
	
	/**
	 *  Crea el servicio de control.
	 *
	 *  @param config   configuración de la pasarela
	 *  @param clientIp dirección local del cliente
	 *  @param clientId identificador del cliente, usado en los ficheros de traza
	 *  @throws Exception si no se puede crear el emisor de controles
	 */
	public ControlService(GatewayConfig config, String clientIp, String clientId) throws Exception {
		this.sender = new ControlSender(clientIp, EncodingType.XML, clientId);
		this.serversHost = config.getServersHost();
		this.basePort = config.getControlBasePort();
	}
	
	/**
	 *  Envía un control a un servidor y devuelve su respuesta.
	 *
	 *  @param serverId id del servidor de destino
	 *  @param type     tipo de control
	 *  @param params   parámetros del control
	 *  @return respuesta del servidor
	 *  @throws IllegalArgumentException si el servidor o los parámetros no son válidos
	 *  @throws IllegalStateException    si el servidor no responde tras los reintentos
	 */
	public synchronized ControlResponse execute(int serverId, ControlType type, Map<String, String> params) {
		checkServerId(serverId);
		Map<String, String> p = params == null ? new HashMap<>() : new HashMap<>(params);
		checkParams(type, p);
		
		int port = basePort + serverId - 1;
		ControlResponse response = sender.send(serversHost, port, serverId, type, p);
		
		if (response == null) {
			throw new IllegalStateException("No response from server " + serverId);
		}
		
		return response;
	}
	
	/**
	 *  Envía un control deduciendo su tipo a partir del parámetro recibido.
	 *  Es la forma en que llegan las peticiones de REST y MQTT, por ejemplo
	 *  {@code srv=1&freq=2}.
	 *
	 *  @param serverId id del servidor de destino
	 *  @param params   parámetros de la petición
	 *  @return respuesta del servidor
	 *  @throws IllegalArgumentException si no se puede deducir el tipo o los datos no son válidos
	 *  @throws IllegalStateException    si el servidor no responde tras los reintentos
	 */
	public ControlResponse execute(int serverId, Map<String, String> params) {
		return execute(serverId, inferType(params), params);
	}
	
	/**
	 *  Deduce el tipo de control a partir de los parámetros. Debe haber exactamente
	 *  uno de {@code freq}, {@code encoding}, {@code unit} (junto con {@code variable})
	 *  o {@code toggle}.
	 *
	 *  @param params parámetros de la petición
	 *  @return tipo de control
	 *  @throws IllegalArgumentException si no hay ningún parámetro reconocido o hay más de uno
	 */
	public static ControlType inferType(Map<String, String> params) {
		if (params == null) {
			throw new IllegalArgumentException("No parameter to change");
		}
		
		ControlType type = null;
		int count = 0;
		
		if (params.containsKey("freq")) {
			type = ControlType.CHANGE_FREQ;
			count++;
		}
		
		if (params.containsKey("encoding")) {
			type = ControlType.CHANGE_ENCODING;
			count++;
		}
		
		if (params.containsKey("unit")) {
			type = ControlType.CHANGE_UNITS;
			count++;
		}
		
		if (params.containsKey("toggle")) {
			type = ControlType.TOGGLE_ACTIVE;
			count++;
		}
		
		if (count == 0) {
			throw new IllegalArgumentException("No parameter to change (use freq, encoding, unit or toggle)");
		}
		
		if (count > 1) {
			throw new IllegalArgumentException("Only one parameter can be changed per request");
		}
		
		return type;
	}
	
	/**
	 *  Comprueba que el id de servidor está en el rango válido.
	 *
	 *  @param serverId id a comprobar
	 *  @throws IllegalArgumentException si está fuera de rango
	 */
	private void checkServerId(int serverId) {
		if (serverId < MIN_SERVER_ID || serverId > MAX_SERVER_ID) {
			throw new IllegalArgumentException("Server id must be between " + MIN_SERVER_ID + " and " + MAX_SERVER_ID);
		}
	}
	
	/**
	 *  Comprueba los parámetros obligatorios de cada tipo de control y los normaliza.
	 *  Los rangos concretos (por ejemplo, la frecuencia permitida) los sigue validando
	 *  el servidor, que responde con error si no son aceptables.
	 *
	 *  @param type   tipo de control
	 *  @param params parámetros, que se modifican para dejarlos normalizados
	 *  @throws IllegalArgumentException si falta un parámetro o su formato no es válido
	 */
	private void checkParams(ControlType type, Map<String, String> params) {
		switch (type) {
			case CHANGE_FREQ:
				String freq = required(params, "freq");
				try {
					Integer.parseInt(freq);
				
				} catch (NumberFormatException e) {
					throw new IllegalArgumentException("freq must be an integer: " + freq);
				}
				
				params.put("freq", freq);
				break;
				
			case CHANGE_ENCODING:
				String encoding = required(params, "encoding").toUpperCase();
				try {
					EncodingType.valueOf(encoding);
					
				} catch (IllegalArgumentException e) {
					throw new IllegalArgumentException("encoding must be XML or JSON: " + encoding);
				}
				
				params.put("encoding", encoding);
				break;
				
			case CHANGE_UNITS:
				params.put("variable", required(params, "variable"));
				params.put("unit", required(params, "unit"));
				break;
				
			case TOGGLE_ACTIVE:
				params.remove("toggle");
				break;
			
			default:
				throw new IllegalArgumentException("Unsupported control type: " + type);
		}
	}
	
	/**
	 *  Devuelve un parámetro obligatorio sin espacios a los lados.
	 *
	 *  @param params parámetros
	 *  @param key    nombre del parámetro
	 *  @return valor del parámetro
	 *  @throws IllegalArgumentException si falta o está vacío
	 */
	private static String required(Map<String, String> params, String key) {
		String value = params.get(key);
		if (value == null || value.trim().isEmpty()) {
			throw new IllegalArgumentException("Missing parameter: " + key);
		}
		
		return value.trim();
	}
}