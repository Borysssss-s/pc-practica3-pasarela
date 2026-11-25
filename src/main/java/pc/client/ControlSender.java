package pc.client;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketTimeoutException;
import java.net.InetAddress;

import java.util.Map;
import java.util.logging.Logger;

import org.xml.sax.SAXException;

import pc.common.model.ControlMessage;
import pc.common.model.ControlResponse;
import pc.common.model.enums.ControlType;
import pc.common.model.enums.EncodingType;

import pc.common.protocol.PacketBuilder;
import pc.common.protocol.PacketParser;
import pc.common.protocol.ProtocolHeader;

import pc.common.serialization.MessageSerializer;
import pc.common.serialization.SerializerFactory;
import pc.common.storage.MessageStore;
import pc.common.validation.XMLValidator;

/**
 * Envía mensajes de control a un servidor por unicast y espera su respuesta.
 * <p>
 * Cada envío usa un socket nuevo con un puerto efímero asignado por el sistema,
 * de forma que varios clientes del mismo equipo no compiten por un puerto fijo y
 * el servidor responde siempre al puerto de origen del control.
 * <p>
 * Como UDP no garantiza la entrega, si no llega respuesta en {@link #TIMEOUT_MS}
 * el control se reenvía hasta {@link #MAX_ATTEMPTS} veces. Todos los intentos
 * llevan el mismo {@code requestId}, lo que permite al servidor reconocer los
 * duplicados y no aplicar dos veces el mismo control.
 */
public class ControlSender {
	
	/** Tamaño del búfer de recepción de la respuesta, en bytes. */
	private static final int BUFFER_SIZE = 4096;
	
	/** Tiempo máximo de espera de la respuesta en cada intento, en milisegundos. */
	private static final int TIMEOUT_MS = 2000;
	
	/** Número máximo de envíos de un mismo control. */
	private static final int MAX_ATTEMPTS = 3;
	
	private static final Logger logger = Logger.getLogger(ControlSender.class.getName());
	
	/** Dirección IP del cliente, incluida en los mensajes de control. */
	private final String clientIp;
	
	/** Codificación con la que se envían los controles. */
	private final EncodingType encoding;
	
	/** Validador de las respuestas XML recibidas. */
	private final XMLValidator validator;
	
	/** Identificador del cliente (PID), usado para distinguir sus ficheros de traza. */
	private final String clientId;
	
	/**
	 * Crea el emisor de mensajes de control.
	 *
	 * @param clientIp dirección IP del cliente
	 * @param encoding codificación con la que se enviarán los controles
	 * @param clientId identificador del cliente, incluido en el nombre de los ficheros de traza
	 * @throws SAXException si no se pueden cargar los esquemas XSD del validador
	 */
	public ControlSender(String clientIp, EncodingType encoding, String clientId) throws SAXException {
		this.clientIp = clientIp;
		this.encoding = encoding;
		this.validator = new XMLValidator();
		this.clientId = clientId;
	}
	
	/**
	 * Envía un mensaje de control a un servidor y devuelve su respuesta.
	 * <p>
	 * El mensaje se serializa una sola vez y se reenvía igual en cada intento. La
	 * respuesta recibida se guarda en las trazas, se valida si es XML y se
	 * deserializa según la codificación indicada en su cabecera.
	 * <p>
	 * Este método no lanza excepciones: cualquier error, incluido agotar los
	 * reintentos, se devuelve como una respuesta fallida. Un timeout no garantiza
	 * que el control no se aplicara, ya que pudieron perderse solo las respuestas.
	 *
	 * @param serverIp    dirección IP del servidor
	 * @param serverPort  puerto de control del servidor
	 * @param serverId    identificador del servidor
	 * @param controlType tipo de control
	 * @param parameters  parámetros del control
	 * @return respuesta del servidor, o una respuesta fallida si no se obtuvo una válida
	 */
	public ControlResponse send(String serverIp, int serverPort, int serverId, ControlType controlType, Map<String, String> parameters) {
		try (DatagramSocket socket = new DatagramSocket()) {
			socket.setSoTimeout(TIMEOUT_MS);

			ControlMessage msg = new ControlMessage(serverId, encoding, controlType, clientIp, socket.getLocalPort());
			parameters.forEach(msg::addParameter);

			MessageSerializer serializer = SerializerFactory.getSerializer(encoding);
			ProtocolHeader header = new ProtocolHeader(msg.getType(), encoding, serverId, serverPort);
			String payload = serializer.serialize(msg);
			byte[] data = PacketBuilder.build(header, payload);

			DatagramPacket packet = new DatagramPacket(data, data.length, InetAddress.getByName(serverIp), serverPort);
			DatagramPacket response = sendWithRetries(socket, packet, serverId, controlType);

			if (response == null) {
				return new ControlResponse(serverId, encoding, false,
					"Timeout: no response after " + MAX_ATTEMPTS + " attempts");
			}

			PacketParser parser = PacketParser.parse(response.getData(), response.getLength());
			ProtocolHeader replyHeader = parser.getHeader();
			String replyPayload = parser.getPayload();

			MessageStore.save("client" + clientId + "_resp_srv" + serverId, replyPayload, replyHeader.getEncoding());

			if (replyHeader.getEncoding() == EncodingType.XML) {
				if (!validator.validateResponse(replyPayload)) {
					logger.warning("Control response XML validation failed");
					return new ControlResponse(serverId, encoding, false, "Invalid response: XML validation failed");
				}
				logger.info("[Client] Response XML message validated successfully");
			}

			MessageSerializer respSerial = SerializerFactory.getSerializer(replyHeader.getEncoding());
			ControlResponse resp = (ControlResponse) respSerial.deserialize(replyPayload, ControlResponse.class);

			logger.info("[Client] Response received: " + resp);
			return resp;

		} catch (Exception e) {
			logger.severe("Error sending control message: " + e.getMessage());
			return new ControlResponse(serverId, encoding, false, "Error: " + e.getMessage());
		}
	}
	
	/**
	 * Envía el datagrama y espera la respuesta, reenviándolo si se agota el tiempo
	 * de espera, hasta un máximo de {@link #MAX_ATTEMPTS} intentos.
	 * <p>
	 * Todos los intentos usan el mismo socket, de modo que una respuesta retrasada
	 * de un intento anterior también se acepta.
	 *
	 * @param socket      socket por el que se envía y se recibe
	 * @param packet      datagrama con el control ya serializado
	 * @param serverId    identificador del servidor, para los mensajes de log
	 * @param controlType tipo de control, para los mensajes de log
	 * @return datagrama de respuesta, o {@code null} si no se recibió ninguno
	 * @throws IOException si se produce un error de E/S distinto del timeout
	 */
	private DatagramPacket sendWithRetries(DatagramSocket socket, DatagramPacket packet, int serverId, ControlType controlType)  throws IOException {
		for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
			socket.send(packet);
			logger.info("[Client] Control sent to server " + serverId + ": " + controlType + " (attempt " + attempt + "/" + MAX_ATTEMPTS + ")");
			
			byte[] buf = new byte[BUFFER_SIZE];
			DatagramPacket response = new DatagramPacket(buf, buf.length);
			
			try {
				socket.receive(response);
				return response;
				
			} catch (SocketTimeoutException e) {
				logger.warning("[Client] No response from server " + serverId + " (attempt " + attempt + "/" + MAX_ATTEMPTS + ")");
			}
		}
		
		return null;
	}
}