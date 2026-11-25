package pc.server;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.logging.Logger;

import pc.common.model.ControlMessage;
import pc.common.model.ControlResponse;
import pc.common.model.enums.EncodingType;
import pc.common.protocol.PacketBuilder;
import pc.common.protocol.PacketParser;
import pc.common.protocol.ProtocolHeader;
import pc.common.serialization.MessageSerializer;
import pc.common.serialization.SerializerFactory;
import pc.common.storage.MessageStore;
import pc.common.validation.XMLValidator;

/**
 * Hilo del servidor que recibe los mensajes de control, los aplica y responde.
 * <p>
 * Atiende los controles de forma iterativa, de uno en uno, en el puerto de
 * control del servidor. Por cada control: lo guarda en las trazas, lo valida si
 * es XML, lo deserializa, lo aplica sobre el estado o los sensores y envía la
 * respuesta a la dirección y el puerto de origen del datagrama.
 * <p>
 * Para que los reenvíos del cliente no apliquen dos veces el mismo control, se
 * guarda la respuesta de los últimos controles procesados por su
 * {@code requestId}; si llega uno repetido, se reenvía la respuesta guardada.
 * <p>
 * Con la propiedad {@code pc.dropRate} se pueden simular pérdidas, descartando
 * al azar una fracción de los controles recibidos y de las respuestas.
 */
public class ControlReceiver extends Thread {
	
	/** Tamaño del búfer de recepción de cada datagrama, en bytes. */
	private static final int BUFFER_SIZE = 4096;
	
	/** Número de respuestas que se recuerdan para detectar controles duplicados. */
	private static final int CACHE_SIZE = 100;
	
	/**
	 * Probabilidad, entre 0 y 1, de descartar un control recibido o una respuesta.
	 * Se lee de la propiedad {@code pc.dropRate}; por defecto 0, sin pérdidas.
	 */
	private static final double DROP_RATE = Double.parseDouble(System.getProperty("pc.dropRate", "0"));
	
	private static final Logger logger = Logger.getLogger(ControlReceiver.class.getName());
	
	/** Generador aleatorio para simular las pérdidas. */
	private final Random random = new Random();
	
	/**
	 * Respuestas de los últimos controles procesados, por {@code requestId}.
	 * Al superar {@link #CACHE_SIZE} entradas se descarta la más antigua. No
	 * necesita sincronización porque solo la usa este hilo.
	 */
	private final Map<String, ControlResponse> responseCache = new LinkedHashMap<String, ControlResponse>() {
		
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, ControlResponse> eldest) {
			return size() > CACHE_SIZE;
		}
	};
	
	/** Estado del servidor, compartido con el emisor de tramas. */
	private final ServerState state;
	
	/** Sensores del servidor, a los que se aplican los cambios de unidad. */
	private final List<SensorSource> sources;
	
	/** Validador de los controles XML recibidos. */
	private final XMLValidator validator;
	
	/**
	 * Crea el receptor de controles.
	 *
	 * @param state   estado del servidor
	 * @param sources sensores del servidor
	 * @throws Exception si no se pueden cargar los esquemas XSD del validador
	 */
	public ControlReceiver(ServerState state, List<SensorSource> sources) throws Exception {
		this.state = state;
		this.sources = sources;
		this.validator = new XMLValidator();
	}
	
	/**
	 * Abre el socket en el puerto de control y atiende controles en bucle hasta
	 * que el hilo se interrumpe.
	 */
	@Override
	public void run() {
		try (DatagramSocket socket = new DatagramSocket(state.getControlPort())) {
			logger.info("[Server " + state.getServerId() + "] Listening for control messages on port " + state.getControlPort());
			
			while (!Thread.interrupted()) {
				byte[] buf = new byte[BUFFER_SIZE];
				DatagramPacket packet = new DatagramPacket(buf, buf.length);
				socket.receive(packet);
				
				handlePacket(socket, packet);
			}
			
		} catch (Exception e) {
			logger.severe("Error in ControlReceiver: " + e.getMessage());
		}
	}
	
	/**
	 * Procesa un control recibido y envía la respuesta.
	 * <p>
	 * El control se guarda en la caché antes de enviar la respuesta, de modo que,
	 * si la respuesta se pierde, el reenvío del cliente se reconoce como duplicado
	 * y no se vuelve a aplicar. Un control XML no válido recibe una respuesta de
	 * error. Cualquier otro error se registra sin detener el receptor.
	 *
	 * @param socket socket de control, usado también para responder
	 * @param packet datagrama recibido
	 */
	private void handlePacket(DatagramSocket socket, DatagramPacket packet) {
		try {
			if (simulateLoss()) {
				logger.warning("[Server " + state.getServerId() + "] Simulated loss of incoming control");
				return;
			}
			
			PacketParser parser = PacketParser.parse(packet.getData(), packet.getLength());
			
			ProtocolHeader header = parser.getHeader();
			String payload = parser.getPayload();
			
			MessageStore.save("server" + state.getServerId() + "_ctrl", payload, header.getEncoding());
			
			if (header.getEncoding() == EncodingType.XML) {
				if (!validator.validateControl(payload)) {
					logger.warning("Control message XML validation failed");
					sendResponse(socket, packet, new ControlResponse(state.getServerId(), state.getEncoding(), false, "Invalid control message: XML validation failed"));
					return;
				}
				logger.info("[Server " + state.getServerId() + "] Control XML message validated successfully");
			}
			
			MessageSerializer serializer = SerializerFactory.getSerializer(header.getEncoding());
			ControlMessage msg = (ControlMessage) serializer.deserialize(payload, ControlMessage.class);
			
			logger.info("[Server " + state.getServerId() + "] Control received: " + msg);
			
			ControlResponse response = responseCache.get(msg.getRequestId());
			
			if (response != null) {
				logger.info("[Server " + state.getServerId() + "] Duplicate control, resending cached response");
			
			} else {
				response = processControl(msg);
				
				if (msg.getRequestId() != null) {
					responseCache.put(msg.getRequestId(), response);
				}
			}
			
			if (simulateLoss()) {
				logger.warning("[Server " + state.getServerId() + "] Simulated loss of response");
				return;
			}
			
			sendResponse(socket, packet, response);
			
		} catch (Exception e) {
			logger.severe("Error handling control packet: " + e.getMessage());
		}
	}
	
	/**
	 * Aplica un control sobre el estado del servidor o sus sensores.
	 * <p>
	 * Los parámetros no válidos no modifican el estado: se devuelve una respuesta
	 * de error con el motivo.
	 *
	 * @param msg control recibido
	 * @return respuesta con el resultado de aplicar el control
	 */
	private ControlResponse processControl(ControlMessage msg) {
		try {
			switch (msg.getControlType()) {
				case CHANGE_ENCODING:
					EncodingType enc = EncodingType.valueOf(msg.getParameters().get("encoding"));
					state.setEncoding(enc);
					return new ControlResponse(state.getServerId(), state.getEncoding(), true, "Encoding changed to " + enc); 
				case CHANGE_FREQ:
					int freq;
					try {
						freq = Integer.parseInt(msg.getParameters().get("freq"));
						
					} catch (NumberFormatException e) {
						return new ControlResponse(state.getServerId(), state.getEncoding(), false, "Frequency must be an integer");
					}
					state.setFreqHz(freq);
					return new ControlResponse(state.getServerId(), state.getEncoding(), true, "Frequency changed to " + freq + " Hz");
				case TOGGLE_ACTIVE:
					boolean nowActive = state.toggleActive();
					return new ControlResponse(state.getServerId(), state.getEncoding(), true, "Server active: " + nowActive);
				case CHANGE_UNITS:
					return changeUnits(msg);
				default:
					return new ControlResponse(state.getServerId(), state.getEncoding(), false, "Unknown control type");
					
			}
		} catch (Exception e) {
			return new ControlResponse(state.getServerId(), state.getEncoding(), false, "Error processing control: " + e.getMessage());
		}
	}
	
	/**
	 * Serializa y envía una respuesta al origen del control.
	 * <p>
	 * Se responde a la dirección y el puerto de origen del datagrama recibido, y
	 * no a los indicados dentro del mensaje, porque los primeros son los reales.
	 * La respuesta usa la codificación actual del servidor, que ya incluye el
	 * cambio si el control era {@code CHANGE_ENCODING}.
	 *
	 * @param socket   socket de control
	 * @param request  datagrama del control al que se responde
	 * @param response respuesta a enviar
	 * @throws Exception si falla la serialización o el envío
	 */
	private void sendResponse(DatagramSocket socket, DatagramPacket request, ControlResponse response) throws Exception {
		EncodingType encoding = state.getEncoding();
		MessageSerializer serializer = SerializerFactory.getSerializer(encoding);
		
		ProtocolHeader header = new ProtocolHeader(response.getType(), encoding, state.getServerId(), state.getControlPort());
		String payload = serializer.serialize(response);
		byte[] data = PacketBuilder.build(header, payload);
		
		DatagramPacket packet = new DatagramPacket(data, data.length, request.getAddress(), request.getPort());
		socket.send(packet);
		
		logger.info("[Server " + state.getServerId() + "] Response sent: " + response);
	}
	
	/**
	 * Aplica un control de cambio de unidad sobre una variable del servidor.
	 * <p>
	 * Si la variable no existe se responde con error. Si la unidad es desconocida
	 * o de otra magnitud, la excepción la convierte en error {@link #processControl}.
	 *
	 * @param msg control con los parámetros {@code variable} y {@code unit}
	 * @return respuesta con el resultado del cambio
	 */
	private ControlResponse changeUnits(ControlMessage msg) {
		String variable = msg.getParameters().get("variable");
		String unitSymbol = msg.getParameters().get("unit");
		
		SensorSource source = findSource(variable);
		if (source == null) {
			return new ControlResponse(state.getServerId(), state.getEncoding(), false, "Unknown variable: " + variable);
		}
		
		Unit oldUnit = source.getCurrentUnit();
		Unit newUnit = Unit.fromSymbol(unitSymbol);
		source.setUnit(newUnit);
		
		return new ControlResponse(state.getServerId(), state.getEncoding(), true, "Unit of " + source.getName() + " changed from " + oldUnit.getSymbol() + " to " + newUnit.getSymbol());
	}
	
	/**
	 * Busca un sensor del servidor por su nombre, sin distinguir mayúsculas.
	 *
	 * @param name nombre de la variable
	 * @return sensor encontrado, o {@code null} si el servidor no tiene esa variable
	 */
	private SensorSource findSource(String name) {
		for (SensorSource source : sources) {
			if (source.getName().equalsIgnoreCase(name)) {
				return source;
			}
		}
		
		return null;
	}
	
	/**
	 * Decide al azar si se simula la pérdida de un mensaje.
	 *
	 * @return {@code true} si el mensaje debe descartarse
	 */
	private boolean simulateLoss() {
		return DROP_RATE > 0 && random.nextDouble() < DROP_RATE;
	}
}