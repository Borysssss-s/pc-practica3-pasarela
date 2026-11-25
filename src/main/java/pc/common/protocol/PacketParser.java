package pc.common.protocol;

import java.nio.charset.StandardCharsets;

/**
 * Separa un datagrama recibido en su cabecera y su contenido.
 * <p>
 * Es la operación inversa de {@link PacketBuilder}. Las instancias se obtienen
 * con {@link #parse(byte[], int)}.
 */
public class PacketParser {

	/** Separador entre la cabecera y el contenido. */
	private static final String SEP = "\n";

	/** Cabecera del datagrama. */
	private ProtocolHeader header;
	
	/** Mensaje serializado en XML o JSON. */
	private String payload;

	private PacketParser(ProtocolHeader header, String payload) {
		this.header = header;
		this.payload = payload;
	}

	/**
	 * Analiza los bytes de un datagrama recibido.
	 * <p>
	 * Solo se leen los {@code length} primeros bytes: el búfer de recepción es
	 * mayor que el datagrama, y el resto contiene bytes nulos que corromperían
	 * el contenido.
	 *
	 * @param data   búfer de recepción
	 * @param length número de bytes recibidos realmente
	 * @return datagrama separado en cabecera y contenido
	 * @throws IllegalArgumentException si no se encuentra el separador o la cabecera no es válida
	 */
	public static PacketParser parse(byte[] data, int length) {
		String packet = new String(data, 0, length, StandardCharsets.UTF_8);
		int sep = packet.indexOf(SEP);

		if (sep == -1) {
			throw new IllegalArgumentException("Malformed package: separator not found");
		}

		ProtocolHeader header = ProtocolHeader.deserialize(packet.substring(0, sep));
		String payload = packet.substring(sep + 1);
		return new PacketParser(header, payload);
	}

	public ProtocolHeader getHeader() {
		return header;
	}

	public String getPayload() {
		return payload;
	}
}