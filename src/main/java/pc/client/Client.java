package pc.client;

import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.logging.Logger;

import pc.common.model.ControlResponse;
import pc.common.model.enums.ControlType;
import pc.common.model.enums.EncodingType;
import pc.common.serialization.xml.XMLParserConfig;
import pc.common.serialization.xml.XMLParserType;
import pc.gateway.ControlService;
import pc.gateway.GatewayConfig;
import pc.gateway.LatestValuesStore;
import pc.gateway.http.HttpGateway;
import pc.gateway.http.HttpsGateway;
import pc.gateway.http.Router;
import pc.gateway.jaxrs.JerseyGateway;
import pc.gateway.mail.MailGateway;
import pc.gateway.mqtt.MqttGateway;
import pc.gateway.rest.RestHandler;

/**
 * Punto de entrada del cliente.
 * <p>
 * Arranca un {@link BroadcastReceiver} en segundo plano para recibir y mostrar las
 * tramas de los servidores, y atiende en el hilo principal el menú de control con
 * el que el usuario envía mensajes de control a un servidor concreto.
 * <p>
 * Las tramas se muestran continuamente; al pulsar Enter se abre el menú y la
 * visualización se pausa hasta que termina la operación.
 * <p>
 * Además actúa como pasarela: guarda los últimos valores recibidos de cada
 * estación en un {@link LatestValuesStore} para los accesos remotos.
 */
public class Client {
	
	/** Puerto de control del servidor 1; el del servidor N es esta base más N - 1. */
	private static final int BASE_CONTROL_PORT = 9877;
	
	private static final Logger logger = Logger.getLogger(Client.class.getName());
	
	/**
	 * Inicia el cliente: obtiene su identificador, arranca el receptor de tramas
	 * y los accesos HTTP, HTTPS y REST de la pasarela, y ejecuta el bucle del menú de 
	 * control hasta que el usuario elige salir.
	 * <p>
	 * El identificador es el PID del proceso, que distingue los ficheros de traza
	 * cuando hay varios clientes en el mismo equipo. La visualización se reanuda en
	 * un bloque {@code finally} para que no quede pausada si una operación falla,
	 * salvo al salir, para no volcar tramas después del cierre.
	 *
	 * @param args no se utilizan
	 * @throws Exception si no se puede obtener la dirección local o cargar los esquemas XSD
	 */
	public static void main(String[] args) throws Exception {
		Locale.setDefault(Locale.ENGLISH);
		
		String clientId = ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
		logger.info("Client id: " + clientId);
		
		String clientIp = InetAddress.getLocalHost().getHostAddress();
		
		LatestValuesStore store = new LatestValuesStore();
		
		BroadcastReceiver receiver = new BroadcastReceiver(clientId, store);
		receiver.setDaemon(true);
		receiver.start();
		
		GatewayConfig config = new GatewayConfig();
		ControlService control = new ControlService(config, clientIp, clientId);
		RestHandler rest = new RestHandler(store, control);
		Router router = new Router(store, config, rest);
		
		HttpGateway http = new HttpGateway(config.getHttpPort(), router);
		http.setDaemon(true);
		http.start();
		
		HttpsGateway https = new HttpsGateway(config.getHttpsPort(), router, config.getKeystorePath(), config.getKeystorePassword());
		https.setDaemon(true);
		https.start();
		
		JerseyGateway jaxrs = new JerseyGateway(config.getJaxrsPort(), store, control);
		jaxrs.start();
		
		MqttGateway mqtt = new MqttGateway(config, control, store, clientId);
		mqtt.start();
		store.addListener(mqtt);
		
		MailGateway mail = new MailGateway(config, store);
		mail.setDaemon(true);
		mail.start();
		
		ControlSender sender = new ControlSender(clientIp, EncodingType.XML, clientId);
		Scanner scanner = new Scanner(System.in);
		
		System.out.println("Receiving data. Press Enter to open the control menu.");
		
		while (true) {
			scanner.nextLine();
			receiver.pauseDisplay();
			
			boolean exit = false;
			try {
				printMenu();
				String input = scanner.nextLine().trim();
				
				if (input.equals("0")) {
					exit = true;
				} else {
					handleInput(input, sender, scanner);
				}
			} finally {
				if (!exit) {
					receiver.resumeDisplay();
				}
			}
			
			if (exit) {
				http.shutdown();
				https.shutdown();
				jaxrs.stop();
				mqtt.stop();
				mail.shutdown();
				logger.info("Client shutting down.");
				break;
			}
			
		}
		scanner.close();
	}
	
	/**
	 * Muestra las opciones del menú de control, incluido el parser XML en uso.
	 */
	private static void printMenu() {
		System.out.println("\n=== CONTROL MENU ===");
        System.out.println("1. Change encoding (XML/JSON)");
        System.out.println("2. Change frequency");
        System.out.println("3. Toggle active");
        System.out.println("4. Change units");
        System.out.println("5. Change XML parser (current: " + XMLParserConfig.getType() + ")");
        System.out.println("0. Exit");
        System.out.println("Any other key. Cancel");
        System.out.print("Option: ");
	}
	
	/**
	 * Procesa la opción elegida en el menú.
	 * <p>
	 * La opción 5 es un ajuste local del cliente y no envía nada por la red. Las
	 * opciones 1 a 4 piden el servidor de destino y los parámetros del control,
	 * lo envían y muestran la respuesta. Cualquier otra entrada cancela la operación.
	 *
	 * @param input   opción introducida por el usuario
	 * @param sender  emisor de los mensajes de control
	 * @param scanner lector de la entrada estándar
	 */
	private static void handleInput(String input, ControlSender sender, Scanner scanner) {
		if (input.equals("5")) {
			changeXmlParser(scanner);
			return;
		}
		
		if (!input.matches("[1-4]")) {
	        System.out.println("Cancelled.");
	        return;
	    }
		
		int serverId = readServerId(scanner);
		if (serverId == -1) {
			return;
		}
		
		int serverPort = BASE_CONTROL_PORT + serverId - 1;
		String serverIp = "127.0.0.1";
		
		Map<String, String> params = new HashMap<>();
		ControlType type;
		
		switch (input) {
			case "1":
				type = ControlType.CHANGE_ENCODING;
				System.out.print("Encoding (XML/JSON): ");
				params.put("encoding", scanner.nextLine().trim().toUpperCase());
				break;
			case "2":
				type = ControlType.CHANGE_FREQ;
				System.out.print("Frequency (Hz): ");
				params.put("freq", scanner.nextLine().trim());
				break;
			case "3":
				type = ControlType.TOGGLE_ACTIVE;
				break;
			default:
				type = ControlType.CHANGE_UNITS;
				System.out.print("Variable name: ");
				params.put("variable", scanner.nextLine().trim());
				System.out.print("New unit (degC, degF, K, hPa, kPa, mmHg, ug/m3, mg/m3, km/h, m/s, kn): ");
				params.put("unit", scanner.nextLine().trim());
				break;
		}
		
		ControlResponse response = sender.send(serverIp, serverPort, serverId, type, params);
		System.out.println("\nResponse: " + response);
	}
	
	/**
	 * Pide al usuario el identificador del servidor de destino.
	 *
	 * @param scanner lector de la entrada estándar
	 * @return identificador entre 1 y 3, o -1 si la entrada no es válida
	 */
	private static int readServerId(Scanner scanner) {
		System.out.print("Server ID (1-3): ");
		
		try {
			int id = Integer.parseInt(scanner.nextLine().trim());
			if (id >= 1 && id <= 3) {
				return id;
			}
		} catch (NumberFormatException e) {
			// Se trata igual que un valor fuera de rango
		}
		System.out.println("Invalid server ID. Cancelled.");
		return -1;
	}
	
	/**
	 * Cambia el parser XML (DOM o SAX) con el que este cliente analiza los mensajes
	 * recibidos. El cambio se aplica a partir del siguiente mensaje.
	 *
	 * @param scanner lector de la entrada estándar
	 */
	private static void changeXmlParser(Scanner scanner) {
		System.out.print("XML parser (DOM/SAX): ");
		String value = scanner.nextLine().trim().toUpperCase();
		
		try {
			XMLParserConfig.setType(XMLParserType.valueOf(value));
			System.out.println("XML parser changed to " + value);
			
		} catch (IllegalArgumentException e) {
			System.out.println("Unknown parser: " + value + ". Cancelled.");
		}
	}
}