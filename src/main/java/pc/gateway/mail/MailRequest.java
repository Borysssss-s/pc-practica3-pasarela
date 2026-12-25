package pc.gateway.mail;

/**
 * Petición recibida por correo, codificada en el asunto del mensaje.
 * <p>
 * Formato: {@code PPC-METEO PETICION <operación> [estación]}, por ejemplo
 * {@code PPC-METEO PETICION muestra_valores} o {@code PPC-METEO PETICION muestra_valores 2}.
 * Las respuestas llevan {@code RESPUESTA} en lugar de {@code PETICION}, de forma que
 * la pasarela no las confunde con peticiones aunque cliente y servicio usen la misma
 * dirección de correo.
 */
public final class MailRequest {
	
	/** Etiqueta inicial de todos los asuntos del servicio. */
	public static final String TAG = "PPC-METEO";
	
	/** Palabra que identifica una petición. */
	public static final String REQUEST = "PETICION";
	
	/** Palabra que identifica una respuesta. */
	public static final String RESPONSE = "RESPUESTA";
	
	/** Operación de consulta de los últimos valores. */
	public static final String SHOW_VALUES = "muestra_valores";
	
	/** Valor de estación que indica todas las estaciones. */
	public static final int ALL_STATIONS = 0;
	
	/** Operación solicitada, en minúsculas. */
	private final String op;
	
	/** Estación solicitada, o {@link #ALL_STATIONS}. */
	private final int serverId;
	
	/**
	 * Crea una petición ya analizada.
	 *
	 * @param op       operación
	 * @param serverId estación, o {@link #ALL_STATIONS}
	 */
	private MailRequest(String op, int serverId) {
		this.op = op;
		this.serverId = serverId;
	}
	
	/**
	 * Analiza el asunto de un correo.
	 *
	 * @param subject asunto del correo
	 * @return la petición, o {@code null} si el asunto no es una petición del servicio
	 * @throws IllegalArgumentException si es una petición pero está mal formada
	 */
	public static MailRequest parse(String subject) {
		if (subject == null) {
			return null;
		}
		
		String[] words = subject.trim().split("\\s+");
		if (words.length < 2 || !words[0].equalsIgnoreCase(TAG) || !words[1].equalsIgnoreCase(REQUEST)) {
			return null;
		}
		
		if (words.length < 3) {
			throw new IllegalArgumentException("Missing operation in subject");
		}
		
		int serverId = ALL_STATIONS;
		if (words.length > 3) {
			try {
				serverId = Integer.parseInt(words[3]);
				
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException("Invalid station: " + words[3]);
			}
		}
		
		return new MailRequest(words[2].toLowerCase(), serverId);
	}
	
	/**
	 * Construye el asunto de la respuesta a una operación.
	 *
	 * @param op operación respondida
	 * @return asunto {@code PPC-METEO RESPUESTA <op>}
	 */
	public static String responseSubject(String op) {
		return TAG + " " + RESPONSE + " " + op;
	}
	
	/**
	 * @return operación pedida en el asunto
	 */
	public String getOp() {
		return op;
	}
	
	/**
	 * @return id del servidor pedido, o {@link #ALL_STATIONS} si se piden todas
	 */
	public int getServerId() {
		return serverId;
	}
}
