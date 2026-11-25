package pc.common.serialization.xml;

import pc.common.model.Message;

/**
 * Analizador de mensajes XML del protocolo.
 * <p>
 * Separa la lectura del XML del resto de la serialización, de forma que
 * {@code XMLSerializer} puede delegar en una implementación DOM o SAX según la
 * configuración, sin que el resto del programa note la diferencia.
 *
 * @see DOMXMLParser
 * @see SAXXMLParser
 * @see XMLParserConfig
 */
public interface XMLParser {
	
	/**
	 * Analiza un mensaje XML y lo reconstruye como la clase indicada.
	 *
	 * @param xml  mensaje XML recibido
	 * @param type clase concreta del mensaje esperado
	 * @return mensaje reconstruido
	 * @throws Exception si el XML no es válido o no corresponde a la clase indicada
	 */
	Message parse(String xml, Class<? extends Message> type) throws Exception;
}