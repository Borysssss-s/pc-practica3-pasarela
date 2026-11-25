package pc.server;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

/**
 * Punto de entrada del servidor.
 * <p>
 * Crea el estado y los sensores del servidor indicado y arranca sus dos hilos:
 * {@link BroadcastSender}, que difunde las tramas periódicamente, y
 * {@link ControlReceiver}, que atiende los mensajes de control. Cada servidor
 * tiene un conjunto distinto de variables.
 */
public class Server {
	
	/** Puerto de control del servidor 1; el del servidor N es esta base más N - 1. */
	private static final int BASE_CONTROL_PORT = 9877;
	
	private static final Logger logger = Logger.getLogger(Server.class.getName());
	
	/**
	 * Inicia el servidor indicado.
	 * <p>
	 * El proceso termina con error si no se indica el identificador o no está
	 * entre 1 y 3. Los hilos no son demonio, así que el servidor sigue en marcha
	 * después de que termine este método.
	 *
	 * @param args {@code args[0]}: identificador del servidor (1, 2 o 3)
	 * @throws Exception si no se puede obtener la dirección local o cargar los esquemas XSD
	 */
	public static void main(String[] args) throws Exception {
		Locale.setDefault(Locale.ENGLISH);
		
		if (args.length < 1) {
			System.err.println("Usage: Server <serverId>");
			System.exit(1);
		}
		
		int serverId = Integer.parseInt(args[0]);
		
		if (serverId < 1 || serverId > 3) {
			System.err.println("Server id must be 1, 2 or 3");
			System.exit(1);
		}
		
		int controlPort = BASE_CONTROL_PORT + serverId - 1;
		String serverIp = InetAddress.getLocalHost().getHostAddress();
		
		ServerState state = new ServerState(serverId, controlPort, serverIp);
		
		logger.info("Starting server " + serverId + " on " + serverIp + ":" + controlPort);
		
		List<SensorSource> sources = createSources(serverId);
		
		BroadcastSender sender = new BroadcastSender(state, sources);
		
		ControlReceiver receiver = new ControlReceiver(state, sources);
		
		sender.setDaemon(false);
		receiver.setDaemon(false);
		
		sender.start();
		receiver.start();
		
		logger.info("Server " + serverId + " running. Press Ctrl+C to stop.");
	}
	
	/**
	 * Crea los sensores de un servidor, con su unidad inicial y su rango de valores.
	 *
	 * @param serverId identificador del servidor (1, 2 o 3)
	 * @return sensores del servidor
	 */
	private static List<SensorSource> createSources(int serverId) {
		List<SensorSource> sources = new ArrayList<>();

		switch (serverId) {
			case 1:
				sources.add(new SensorSource("temperatura", Unit.DEG_C, 20, 35));
				sources.add(new SensorSource("humedad", Unit.PERCENT, 40, 80));
				sources.add(new SensorSource("presion", Unit.HPA, 1000, 1020));
				break;
			case 2:
				sources.add(new SensorSource("NO2", Unit.UG_M3, 10, 60));
				sources.add(new SensorSource("SO2", Unit.UG_M3, 5, 35));
				sources.add(new SensorSource("PM10", Unit.UG_M3, 15, 55));
				break;
			case 3:
				sources.add(new SensorSource("O3", Unit.UG_M3, 60, 100));
				sources.add(new SensorSource("CO", Unit.MG_M3, 0.1, 0.6));
				sources.add(new SensorSource("viento", Unit.KM_H, 0, 20));
				break;
		}

		return sources;
	}
}