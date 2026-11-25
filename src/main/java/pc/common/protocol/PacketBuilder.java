package pc.common.protocol;

import java.nio.charset.StandardCharsets;

/**
 * Construye el contenido de los datagramas del protocolo.
 * <p>
 * Cada datagrama está formado por la cabecera en texto, un salto de línea y el
 * mensaje serializado en XML o JSON, todo codificado en UTF-8. La operación
 * inversa la realiza {@link PacketParser}.
 */
public class PacketBuilder {

	/** Separador entre la cabecera y el contenido. */
	private static final String SEP = "\n";

	/**
	 * Construye los bytes de un datagrama a partir de su cabecera y su contenido.
	 *
	 * @param header  cabecera del protocolo
	 * @param payload mensaje serializado en XML o JSON
	 * @return bytes del datagrama, codificados en UTF-8
	 */
	public static byte[] build(ProtocolHeader header, String payload) {
		String packet = header.serialize() + SEP + payload;
		return packet.getBytes(StandardCharsets.UTF_8);
	}
}