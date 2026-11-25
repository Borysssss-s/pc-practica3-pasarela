package pc.common.serialization;

import pc.common.model.Message;

/**
 * Serializador de los mensajes del protocolo.
 * <p>
 * Define la conversión entre los objetos {@link Message} y su representación
 * en texto. Cada formato (XML o JSON) tiene su propia implementación, y
 * {@link SerializerFactory} devuelve la adecuada según la codificación indicada
 * en la cabecera de cada mensaje.
 */
public interface MessageSerializer {

	/**
	 * Convierte un mensaje en texto (<i>marshalling</i>).
	 *
	 * @param message mensaje a serializar
	 * @return representación del mensaje en el formato de la implementación
	 */
	String serialize(Message message);

	/**
	 * Reconstruye un mensaje a partir de su representación en texto (<i>unmarshalling</i>).
	 *
	 * @param data texto del mensaje recibido
	 * @param type clase concreta del mensaje esperado
	 * @return mensaje reconstruido
	 */
	Message deserialize(String data, Class<? extends Message> type);
}