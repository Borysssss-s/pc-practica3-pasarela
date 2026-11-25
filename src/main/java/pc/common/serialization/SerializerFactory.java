package pc.common.serialization;

import pc.common.model.enums.EncodingType;
import pc.common.serialization.json.JSONSerializer;
import pc.common.serialization.xml.XMLSerializer;

/**
 * Fábrica que devuelve el serializador correspondiente a cada codificación.
 * <p>
 * Los receptores la usan con el campo {@code ENC} de la cabecera de cada
 * mensaje, lo que les permite procesar mensajes XML y JSON en el mismo canal.
 * Los serializadores se crean una sola vez y se comparten, ya que no guardan
 * estado entre llamadas.
 */
public class SerializerFactory {
	
	/** Serializador XML compartido. */
	private static final XMLSerializer xmlSerializer = new XMLSerializer();
	
	/** Serializador JSON compartido. */
	private static final JSONSerializer jsonSerializer = new JSONSerializer();
	
	/**
	 * Devuelve el serializador de una codificación.
	 *
	 * @param encoding codificación del mensaje
	 * @return serializador para esa codificación
	 * @throws IllegalArgumentException si la codificación no está soportada
	 */
	public static MessageSerializer getSerializer(EncodingType encoding) {
		switch (encoding) {
		case XML: return xmlSerializer;
		case JSON: return jsonSerializer;
		default: throw new IllegalArgumentException("Unknown encoding: " + encoding);
		}
	}
}