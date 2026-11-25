package pc.common.serialization.xml;

/**
 * Tipos de parser disponibles para analizar los mensajes XML recibidos.
 *
 * @see XMLParserConfig
 */
public enum XMLParserType {
	
	/** Document Object Model: carga el documento completo como un árbol. Ver {@link DOMXMLParser}. */
	DOM,
	
	/** Simple API for XML: recorre el documento de forma secuencial mediante eventos. Ver {@link SAXXMLParser}. */
	SAX
}