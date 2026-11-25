package pc.common.serialization.xml;

/**
 * Configuración global del parser XML (DOM o SAX) que usa el proceso para
 * analizar los mensajes recibidos.
 * <p>
 * El valor inicial se lee de la propiedad del sistema {@code pc.xmlParser}
 * ({@code -Dpc.xmlParser=SAX}), con DOM por defecto, y puede cambiarse durante
 * la ejecución. Cada proceso tiene su propia configuración, así que el cambio en
 * un cliente no afecta a los demás.
 * <p>
 * El valor es {@code volatile} porque lo cambia el hilo del menú y lo leen los
 * hilos receptores.
 */
public final class XMLParserConfig {

	/** Parser XML en uso. */
	private static volatile XMLParserType type = initialType();

	/** Clase de utilidad: no se instancia. */
	private XMLParserConfig() { }

	/**
	 * Devuelve el parser XML en uso.
	 *
	 * @return parser configurado
	 */
	public static XMLParserType getType() {
		return type;
	}

	/**
	 * Cambia el parser XML. Se aplica a partir del siguiente mensaje que se analice.
	 *
	 * @param newType nuevo parser
	 */
	public static void setType(XMLParserType newType) {
		type = newType;
	}

	/**
	 * Obtiene el parser inicial a partir de la propiedad del sistema {@code pc.xmlParser}.
	 *
	 * @return parser indicado en la propiedad, o DOM si no se ha definido
	 * @throws IllegalArgumentException si la propiedad tiene un valor distinto de DOM o SAX
	 */
	private static XMLParserType initialType() {
		String value = System.getProperty("pc.xmlParser", "DOM");
		return XMLParserType.valueOf(value.toUpperCase());
	}
}