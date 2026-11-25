package pc.client;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.logging.Logger;

import pc.common.model.DistributionMessage;
import pc.common.model.SensorVariable;
import pc.common.model.enums.EncodingType;
import pc.common.protocol.PacketParser;
import pc.common.protocol.ProtocolHeader;
import pc.common.serialization.MessageSerializer;
import pc.common.serialization.SerializerFactory;
import pc.common.serialization.xml.XMLParserConfig;
import pc.common.serialization.xml.XMLParserType;
import pc.common.storage.MessageStore;
import pc.common.validation.XMLValidator;

import pc.gateway.LatestValuesStore;

/**
 * Hilo del cliente que recibe las tramas de distribución enviadas por broadcast
 * por los servidores.
 * <p>
 * Por cada trama recibida: la guarda en la carpeta de trazas, la valida contra
 * {@code distribution.xsd} si viene en XML, la deserializa según la codificación
 * indicada en la cabecera, la guarda en el almacén de últimos valores de la
 * pasarela y la muestra por consola.
 * <p>
 * El socket se enlaza con {@code SO_REUSEADDR} activado para que varios clientes
 * del mismo equipo puedan compartir el puerto de difusión.
 * <p>
 * Mientras el usuario tiene abierto el menú de control, la visualización se
 * pausa: las tramas se acumulan en una cola de tamaño limitado y se muestran al
 * cerrar el menú, para no mezclarse con la entrada del usuario.
 */
public class BroadcastReceiver extends Thread {
	
	/** Puerto UDP en el que los servidores difunden las tramas. */
	private static final int BROADCAST_PORT = 9876;
	
	/** Tamaño del búfer de recepción de cada datagrama, en bytes. */
	private static final int BUFFER_SIZE = 4096;
	
	/**
	 * Número máximo de tramas que se conservan mientras el menú está abierto.
	 * Al superarlo se descartan las más antiguas, que siguen guardadas en las trazas.
	 */
	private static final int MAX_PENDING = 50;
	
	private static final Logger logger = Logger.getLogger(BroadcastReceiver.class.getName());
	
	/** Validador de los mensajes XML recibidos. */
	private final XMLValidator validator;
	
	/** Identificador del cliente (PID), usado para distinguir sus ficheros de traza. */
	private final String clientId;
	
	/** Almacén de últimos valores de la pasarela, que se actualiza con cada trama válida. */
	private final LatestValuesStore store;
	
	/** Cerrojo que protege la cola de pendientes y el estado de pausa. */
	private final Object displayLock = new Object();
	
	/** Tramas recibidas mientras la visualización está pausada. */
	private final Deque<String> pending = new ArrayDeque<>();
	
	/** Tramas descartadas de la cola por superar {@link #MAX_PENDING}. */
	private int dropped = 0;
	
	/** Indica si la visualización está pausada porque el menú está abierto. */
	private boolean paused = false;
	
	/**
	 * Crea el receptor de tramas.
	 *
	 * @param clientId identificador del cliente, incluido en el nombre de los ficheros de traza
	 * @param store    almacén de últimos valores en el que se guarda cada trama válida
	 * @throws Exception si no se pueden cargar los esquemas XSD del validador
	 */
	public BroadcastReceiver(String clientId, LatestValuesStore store) throws Exception {
		this.clientId = clientId;
		this.store = store;
		this.validator = new XMLValidator();
	}
	
	/**
	 * Abre el socket de difusión y recibe tramas en bucle hasta que el hilo se interrumpe.
	 * <p>
	 * El socket se crea sin enlazar para poder activar {@code SO_REUSEADDR} antes del
	 * {@code bind}, ya que la opción solo tiene efecto si se configura antes de enlazar.
	 */
	@Override
	public void run() {
		try (DatagramSocket socket = new DatagramSocket(null)) {
			socket.setReuseAddress(true);
			socket.setBroadcast(true);
			socket.bind(new InetSocketAddress(BROADCAST_PORT));
			
			logger.info("[Client] Listening for broadcast on port " + BROADCAST_PORT);
			
			while (!Thread.interrupted()) {
				byte[]  buf = new byte[BUFFER_SIZE];
				DatagramPacket packet = new DatagramPacket(buf, buf.length);
				socket.receive(packet);
				
				handlePacket(packet);
			}
			
		} catch (Exception e) {
			logger.severe("Error in BroadcastReceiver: " + e.getMessage());
		}
	}
	
	/**
	 * Procesa una trama recibida: la guarda, la valida si es XML, la deserializa,
	 * actualiza el almacén de últimos valores y la muestra.
	 * <p>
	 * El parser XML se consulta antes de deserializar para que la etiqueta mostrada
	 * corresponda al que se usó realmente, aunque el usuario lo cambie entretanto.
	 * Cualquier error se registra sin detener la recepción de las siguientes tramas.
	 *
	 * @param packet datagrama recibido
	 */
	private void handlePacket(DatagramPacket packet) {
		try {
			PacketParser parser = PacketParser.parse(packet.getData(), packet.getLength());
			ProtocolHeader header = parser.getHeader();
			String payload = parser.getPayload();
			
			MessageStore.save("client" + clientId + "_srv" + header.getServerId(), payload, header.getEncoding());
			
			if (header.getEncoding() == EncodingType.XML) {
				if (!validator.validateDistribution(payload)) {
					logger.warning("Distribution message XML validation failed");
					return;
				}
			}
			
			XMLParserType parserUsed = XMLParserConfig.getType();
			
			MessageSerializer serializer = SerializerFactory.getSerializer(header.getEncoding());
			DistributionMessage msg = (DistributionMessage) serializer.deserialize(payload, DistributionMessage.class);
			
			store.update(msg);
			
			display(format(msg, header.getEncoding(), parserUsed));
			
		} catch (Exception e) {
			logger.severe("Error handling broadcast packet: " + e.getMessage());
		}
	}
	
	/**
	 * Pausa la visualización de tramas. Las que lleguen a partir de ahora se
	 * acumulan hasta que se llame a {@link #resumeDisplay()}.
	 */
	public void pauseDisplay() {
		synchronized(displayLock) {
			paused = true;
		}
	}
	
	/**
	 * Reanuda la visualización de tramas, mostrando primero las acumuladas
	 * durante la pausa y el número de tramas descartadas, si las hubo.
	 */
	public void resumeDisplay() {
		synchronized(displayLock) {
			if (dropped > 0) {
			    System.out.println("\n--- " + dropped + " older frames not shown (saved in logs/) ---");
			    dropped = 0;
			}
			
			if (!pending.isEmpty()) {
				System.out.println("\n--- " + pending.size() + " frames received while menu was open ---");
				pending.forEach(System.out::println);
				pending.clear();
			}
			
			paused = false;
		}
	}
	
	/**
	 * Muestra una trama por consola o, si la visualización está pausada, la añade
	 * a la cola de pendientes, descartando la más antigua si la cola está llena.
	 *
	 * @param text trama ya formateada
	 */
	private void display(String text) {
		synchronized(displayLock) {
			if (paused) {
				if (pending.size() >= MAX_PENDING) {
					pending.pollFirst();
					dropped++;
				}
				pending.addLast(text);
			} else {
				System.out.println(text);
			}
		}
	}
	
	/**
	 * Construye el texto que se muestra por consola para una trama.
	 * <p>
	 * En las tramas XML se indica también el parser utilizado y que la validación
	 * ha sido correcta; en las JSON solo la codificación.
	 *
	 * @param msg      trama deserializada
	 * @param encoding codificación con la que llegó la trama
	 * @param parser   parser XML con el que se deserializó
	 * @return texto con la cabecera de la trama y una línea por variable
	 */
	private String format(DistributionMessage msg, EncodingType encoding, XMLParserType parser) {
		String label = encoding == EncodingType.XML ? "XML/" + parser + ", validated OK" : encoding.toString();
		
		StringBuilder sb = new StringBuilder();
		sb.append("\n--- Server ").append(msg.getServerId()).append(" [").append(label).append("] ---");
	    
		for (SensorVariable v : msg.getVariables()) {
	        sb.append("\n ").append(v);
	    }
	    return sb.toString();
	}
}