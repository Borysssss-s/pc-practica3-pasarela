package pc.common.protocol;

import pc.common.model.enums.EncodingType;
import pc.common.model.enums.MessageType;

/**
 * Cabecera de texto que precede al contenido de cada datagrama del protocolo.
 * <p>
 * Tiene el formato:
 * <pre>
 * P2|TYPE=DIST|ENC=XML|SRV=1|SRVPORT=9877|TS=1794479721425
 * </pre>
 * El receptor la lee antes que el contenido para saber de qué tipo es el
 * mensaje y con qué formato está codificado, lo que permite recibir mensajes
 * XML y JSON por el mismo canal.
 */
public class ProtocolHeader {

	/** Identificador del protocolo, primer campo de toda cabecera. */
	private static final String MAGIC = "P2";
	
	/** Separador entre campos de la cabecera. */
	private static final String SEP = "|";
	
	/** Tipo de mensaje ({@code TYPE}). */
	private MessageType type;
	
	/** Codificación del contenido ({@code ENC}). */
	private EncodingType encoding;
	
	/** Identificador del servidor ({@code SRV}). */
	private int serverId;
	
	/** Puerto de control del servidor ({@code SRVPORT}). */
	private int serverPort;
	
	/** Marca de tiempo en milisegundos ({@code TS}). */
	private long timestamp;
	
	/**
	 * Crea una cabecera con la marca de tiempo actual.
	 *
	 * @param type       tipo de mensaje
	 * @param encoding   codificación del contenido
	 * @param serverId   identificador del servidor
	 * @param serverPort puerto de control del servidor
	 */
	public ProtocolHeader(MessageType type, EncodingType encoding, int serverId, int serverPort) {
		this.type = type;
		this.encoding = encoding;
		this.serverId = serverId;
		this.serverPort = serverPort;
		this.timestamp = System.currentTimeMillis();
	}
	
	/**
	 * Convierte la cabecera en su representación de texto.
	 *
	 * @return cabecera con el formato del protocolo
	 */
	public String serialize() {
		return MAGIC 						+ SEP +
			   "TYPE=" 		+ type 			+ SEP +
			   "ENC=" 		+ encoding 		+ SEP +
			   "SRV=" 		+ serverId 		+ SEP +
			   "SRVPORT=" 	+ serverPort 	+ SEP +
			   "TS=" 		+ timestamp;
	}
	
	/**
	 * Reconstruye una cabecera a partir de su representación de texto.
	 * <p>
	 * Los campos se leen por posición, en el mismo orden en que los escribe
	 * {@link #serialize()}, y se conserva la marca de tiempo original.
	 *
	 * @param raw cabecera en texto, sin el salto de línea final
	 * @return cabecera reconstruida
	 * @throws IllegalArgumentException si algún campo tiene un valor no válido
	 * @throws ArrayIndexOutOfBoundsException si faltan campos
	 */
	public static ProtocolHeader deserialize(String raw) {
		String[] parts = raw.split("\\" + SEP);
		MessageType  type 		= MessageType.valueOf(parts[1].split("=")[1]);
		EncodingType encoding 	= EncodingType.valueOf(parts[2].split("=")[1]);
		int 		 serverId 	= Integer.valueOf(parts[3].split("=")[1]);
		int 		 serverPort 	= Integer.valueOf(parts[4].split("=")[1]);
		long 		 timestamp 	= Long.parseLong(parts[5].split("=")[1]);
		
		ProtocolHeader header = new ProtocolHeader(type, encoding, serverId, serverPort);
		header.setTimestamp(timestamp);
		return header;
	}

	public MessageType getType() {
		return type;
	}

	public EncodingType getEncoding() {
		return encoding;
	}

	public int getServerId() {
		return serverId;
	}

	public int getServerPort() {
		return serverPort;
	}

	public long getTimestamp() {
		return timestamp;
	}

	public void setTimestamp(long timestamp) {
		this.timestamp = timestamp;
	}
	
	/**
	 * Devuelve la cabecera en su formato de texto.
	 *
	 * @return el resultado de {@link #serialize()}
	 */
	@Override
    public String toString() { 
		return serialize(); 
	}
}