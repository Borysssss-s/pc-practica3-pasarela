package pc.server;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.List;
import java.util.logging.Logger;

import pc.common.model.DistributionMessage;
import pc.common.model.enums.EncodingType;
import pc.common.protocol.PacketBuilder;
import pc.common.protocol.ProtocolHeader;
import pc.common.serialization.MessageSerializer;
import pc.common.serialization.SerializerFactory;

/**
 * Hilo del servidor que difunde periódicamente las tramas de distribución por broadcast.
 * <p>
 * En cada periodo, si el servidor está activo, obtiene una lectura nueva de
 * cada sensor, la serializa con la codificación configurada y la envía a la
 * dirección de difusión. La frecuencia, la codificación y el estado de
 * activación se leen de {@link ServerState} en cada iteración, así que los
 * cambios hechos por los mensajes de control se aplican en la siguiente trama.
 */
public class BroadcastSender  extends Thread {
	
	/** Dirección de difusión limitada a la red local. */
	private static final String BROADCAST_IP = "255.255.255.255";
	
	/** Puerto UDP en el que escuchan los clientes. */
	private static final int BROADCAST_PORT = 9876;
	
	private static final Logger logger = Logger.getLogger(BroadcastSender.class.getName());
	
	/** Estado del servidor, compartido con el receptor de controles. */
	private final ServerState state;
	
	/** Sensores simulados del servidor. */
	private final List<SensorSource> sources;
	
	/**
	 * Crea el emisor de tramas.
	 *
	 * @param state   estado del servidor
	 * @param sources sensores cuyas lecturas se envían en cada trama
	 */
	public BroadcastSender(ServerState state, List<SensorSource> sources) {
		this.state = state;
		this.sources = sources;
	}
	
	/**
	 * Envía tramas en bucle hasta que el hilo se interrumpe, esperando entre
	 * cada una el periodo correspondiente a la frecuencia configurada.
	 * <p>
	 * Un error al enviar una trama solo se registra, para que un fallo puntual
	 * no detenga la difusión de las siguientes.
	 */
	@Override
	public void run() {
		try (DatagramSocket socket = new DatagramSocket()) {
			socket.setBroadcast(true);
			InetAddress broadcastAddress = InetAddress.getByName(BROADCAST_IP);
			
			while (!Thread.interrupted()) {
				if (state.isActive()) {
					try {
						sendBroadcast(socket, broadcastAddress);
						
					} catch (Exception e) {
						logger.warning("Failed to send broadcast: " + e.getMessage());
					}
					
				}
				
				Thread.sleep(1000 / state.getFreqHz());
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch(Exception e) {
			logger.severe("Error in BroadcastSender: " + e.getMessage());
		}
	}
	
	/**
	 * Construye y envía una trama con una lectura nueva de cada sensor.
	 *
	 * @param socket  socket con la difusión activada
	 * @param address dirección de difusión
	 * @throws Exception si falla la serialización o el envío
	 */
	private void sendBroadcast(DatagramSocket socket, InetAddress address) throws Exception {
		EncodingType encoding = state.getEncoding();
		MessageSerializer serializer = SerializerFactory.getSerializer(encoding);
		
		DistributionMessage msg = new DistributionMessage(state.getServerId(), encoding, state.getServerIp(), state.getControlPort());
		
		for (SensorSource source : sources) {
			msg.addVariable(source.read());
		}
		
		ProtocolHeader header = new ProtocolHeader(msg.getType(), encoding, state.getServerId(), state.getControlPort());
		
		String payload = serializer.serialize(msg);
		byte[] data = PacketBuilder.build(header, payload);
		
		DatagramPacket packet = new DatagramPacket(data, data.length, address, BROADCAST_PORT);
		socket.send(packet);
		
		logger.info("[Server " + state.getServerId() + "] Broadcast sent: " + msg);
	}
}