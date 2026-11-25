package pc.common.model;

import pc.common.model.enums.MessageType;
import pc.common.model.enums.EncodingType;

/**
 * Clase base de todos los mensajes del protocolo.
 * <p>
 * Contiene los campos comunes a las tramas de distribución, los mensajes de
 * control y sus respuestas: el tipo de mensaje, el servidor implicado, la marca
 * de tiempo y la codificación.
 */
public abstract class Message {
	
	/** Tipo de mensaje. */
	private MessageType type;
	
	/** Identificador del servidor que envía el mensaje o al que va dirigido. */
	private int serverId;
	
	/** Instante de creación del mensaje, en milisegundos desde la época Unix. */
	private long timestamp;
	
	/** Codificación del mensaje. */
	private EncodingType encoding;
	
	/**
	 * Crea un mensaje con la marca de tiempo actual.
	 *
	 * @param type     tipo de mensaje
	 * @param serverId identificador del servidor
	 * @param encoding codificación del mensaje
	 */
	public Message(MessageType type, int serverId, EncodingType encoding) {
		this.type = type;
		this.serverId = serverId;
		this.encoding = encoding;
		this.timestamp = System.currentTimeMillis();
	}

	public MessageType getType() {
		return type;
	}

	public void setType(MessageType type) {
		this.type = type;
	}

	public int getServerId() {
		return serverId;
	}

	public void setServerId(int serverId) {
		this.serverId = serverId;
	}

	public long getTimestamp() {
		return timestamp;
	}

	/**
	 * Establece la marca de tiempo. Se usa al deserializar un mensaje recibido,
	 * para conservar la del emisor en lugar de la del momento de la recepción.
	 *
	 * @param timestamp marca de tiempo en milisegundos
	 */
	public void setTimestamp(long timestamp) {
		this.timestamp = timestamp;
	}

	public EncodingType getEncoding() {
		return encoding;
	}

	public void setEncoding(EncodingType encoding) {
		this.encoding = encoding;
	}
}