package pc.gateway.mqtt;

/**
 * Construye y analiza los topics MQTT de la pasarela a partir de un prefijo.
 * <p>
 * Estructura, para el prefijo {@code ppc/meteo}:
 * <ul>
 * <li>{@code ppc/meteo/sN/<variable>}: último valor de una variable (retenido).</li>
 * <li>{@code ppc/meteo/sN/control}: peticiones a la estación N.</li>
 * <li>{@code ppc/meteo/sN/estado}: respuestas de la estación N.</li>
 * </ul>
 * Los nombres de variable se pasan a minúsculas. Por eso ninguna variable puede
 * llamarse {@code control} ni {@code estado}.
 */
public final class MqttTopics {
	
	/** Prefijo común de todos los topics, sin barra final. */
	private final String prefix;
	
	/**
	 * Crea el generador de topics.
	 *
	 * @param prefix prefijo común, por ejemplo {@code ppc/meteo}
	 */
	public MqttTopics(String prefix) {
		this.prefix = prefix.endsWith("/") ? prefix.substring(0, prefix.length() - 1) : prefix;
	}
	
	/**
	 * Topic base de una estación.
	 *
	 * @param serverId id de la estación
	 * @return topic {@code prefijo/sN}
	 */
	public String station(int serverId) {
		return prefix + "/s" + serverId;
	}
	
	/**
	 * Topic de una variable de una estación.
	 *
	 * @param serverId id de la estación
	 * @param variable nombre de la variable
	 * @return topic {@code prefijo/sN/variable}
	 */
	public String data(int serverId, String variable) {
		return station(serverId) + "/" + variable.toLowerCase();
	}
	
	/**
	 * Topic de peticiones de una estación.
	 *
	 * @param serverId id de la estación
	 * @return topic {@code prefijo/sN/control}
	 */
	public String control(int serverId) {
		return station(serverId) + "/control";
	}
	
	/**
	 * Topic de respuestas de una estación.
	 *
	 * @param serverId id de la estación
	 * @return topic {@code prefijo/sN/estado}
	 */
	public String status(int serverId) {
		return station(serverId) + "/estado";
	}
	
	/**
	 * Filtro que abarca los topics de peticiones de todas las estaciones.
	 *
	 * @return filtro {@code prefijo/+/control}
	 */
	public String allControl() {
		return prefix + "/+/control";
	}
	
	/**
	 * Obtiene el id de estación de un topic con la forma {@code prefijo/sN/...}.
	 *
	 * @param topic topic recibido
	 * @return id de la estación
	 * @throws IllegalArgumentException si el topic no tiene ese formato
	 */
	public int serverIdFromTopic(String topic) {
		String start = prefix + "/s";
		if (!topic.startsWith(start)) {
			throw new IllegalArgumentException("Unexpected topic: " + topic);
		}
		
		String rest = topic.substring(start.length());
		int slash = rest.indexOf('/');
		String number = slash < 0 ? rest : rest.substring(0, slash);
		
		try {
			return Integer.parseInt(number);
			
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("Invalid station in topic: " + topic);
		}
	}
	
	/**
	 * Filtro que abarca los topics de datos de todas las estaciones. También coincide
	 * con los de control y estado, que el suscriptor debe descartar con {@link #isData(String)}.
	 *
	 * @return filtro {@code prefijo/+/+}
	 */
	public String allData() {
		return prefix + "/+/+";
	}
	
	/**
	 * Indica si un topic es de datos de una estación, y no de control o estado.
	 *
	 * @param topic topic recibido
	 * @return {@code true} si es un topic {@code prefijo/sN/variable}
	 */
	public boolean isData(String topic) {
		return topic.startsWith(prefix + "/s")
			   && !topic.endsWith("/control")
			   && !topic.endsWith("/estado");
	}
	
	/**
	 * Topic de respuestas privado de un cliente. Tiene un nivel más que los de datos
	 * para que no coincida con el filtro {@link #allData()}.
	 *
	 * @param clientId id MQTT del cliente
	 * @return topic {@code prefijo/clientes/clientId/respuesta}
	 */
	public String clientResponse(String clientId) {
		return prefix + "/clientes/" + clientId + "/respuesta";
	}
	
	/**
	 * @return prefijo común de todos los topics
	 */
	public String getPrefix() {
		return prefix;
	}
}
