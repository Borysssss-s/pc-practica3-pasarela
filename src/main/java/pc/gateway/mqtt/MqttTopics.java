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
	
	public String getPrefix() {
		return prefix;
	}
}
