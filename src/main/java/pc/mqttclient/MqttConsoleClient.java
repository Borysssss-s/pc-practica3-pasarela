package pc.mqttclient;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import pc.gateway.GatewayConfig;
import pc.gateway.mqtt.MqttSecurity;
import pc.gateway.mqtt.MqttTopics;

/**
 * Cliente MQTT de consola para el servicio de calidad del aire.
 * <p>
 * Se suscribe a los topics de datos de todas las estaciones y muestra cada valor
 * en cuanto se actualiza. Al pulsar Enter se abre un menú para enviar peticiones
 * a la pasarela por el topic de control de una estación, con QoS 1.
 * <p>
 * Cada petición incluye un {@code requestId}, el {@code clientId} y un topic de
 * respuesta propio del cliente. El cliente espera la respuesta cuyo
 * {@code requestId} coincide con el de su petición.
 */
public class MqttConsoleClient implements MqttCallback {
	
	/** QoS de la suscripción a datos. */
	private static final int QOS_DATA = 0;
	
	/** QoS de peticiones y respuestas. */
	private static final int QOS_CONTROL = 1;
	
	/** Tiempo máximo de espera de una respuesta, en segundos. */
	private static final long RESPONSE_TIMEOUT_S = 10;
	
	/** Generador de topics. */
	private final MqttTopics topics;
	
	/** Identificador único del cliente en el bróker. */
	private final String clientId;
	
	/** Topic privado en el que este cliente recibe las respuestas. */
	private final String responseTopic;
	
	/** Cliente MQTT de Paho. */
	private final MqttClient client;
	
	/** URL del bróker. */
	private final String brokerUrl;
	
	/** Usuario del cliente en el bróker, o vacío si no hay autenticación. */
	private final String user;
	
	/** Contraseña del cliente en el bróker. */
	private final String password;
	
	/** Certificado de la CA para la conexión TLS. */
	private final String caPath;
	
	/** Peticiones enviadas que esperan respuesta, indexadas por requestId. */
	private final Map<String, CompletableFuture<JsonObject>> pending = new ConcurrentHashMap<>();
	
	/** Indica si se muestran los datos; se desactiva mientras el menú está abierto. */
	private volatile boolean showData = true;
	
	/**
	 * Crea el cliente, sin conectarlo todavía.
	 *
	 * @param brokerUrl URL del bróker
	 * @param prefix    prefijo de los topics
	 * @param user      usuario, o cadena vacía si el bróker no pide autenticación
	 * @param password  contraseña del usuario
	 * @param caPath    certificado de la CA, usado si la conexión es TLS
	 * @throws MqttException si la URL del bróker no es válida
	 */
	public MqttConsoleClient(String brokerUrl, String prefix, String user, String password, String caPath) throws MqttException {
		this.topics = new MqttTopics(prefix);
		this.clientId = "consola-" + shortId();
		this.responseTopic = topics.clientResponse(clientId);
		this.brokerUrl = brokerUrl;
		this.user = user;
		this.password = password;
		this.caPath = caPath;
		this.client = new MqttClient(brokerUrl, clientId, new MemoryPersistence());
		this.client.setCallback(this);
	}
	
	/**
	 * Se conecta al bróker y se suscribe a los datos y a su topic de respuestas.
	 *
	 * @throws MqttException            si no se puede conectar o suscribir
	 * @throws GeneralSecurityException si no se puede preparar la conexión TLS
	 * @throws IOException              si no se puede leer el certificado de la CA
	 */
	public void connect() throws MqttException, GeneralSecurityException, IOException {
		MqttConnectOptions options = new MqttConnectOptions();
		options.setCleanSession(true);
		options.setConnectionTimeout(5);
		MqttSecurity.configure(options, brokerUrl, user, password, caPath);
		client.connect(options);
		
		client.subscribe(new String[] {topics.allData(), responseTopic}, new int[] {QOS_DATA, QOS_CONTROL});
	}
	
	/**
	 * Se desconecta del bróker.
	 */
	public void disconnect() {
		try {
			if (client.isConnected()) {
				client.disconnect();
			}
			
			client.close();
			
		} catch (MqttException e) {
			// Se ignora: el cliente se está cerrando
		}
	}
	
	/**
	 * Clasifica cada mensaje recibido: las respuestas completan la petición pendiente
	 * y los datos se muestran por consola. Los de control y estado se ignoran.
	 *
	 * @param topic   topic en el que ha llegado
	 * @param message contenido en JSON
	 */
	@Override
	public void messageArrived(String topic, MqttMessage message) {
		String payload = new String(message.getPayload(), StandardCharsets.UTF_8);
		
		if (topic.equals(responseTopic)) {
			handleResponse(payload);
			
		} else if (topics.isData(topic) && showData) {
			printData(payload);
		}
	}
	
	/**
	 * Avisa de que se ha perdido la conexión con el bróker.
	 *
	 * @param cause motivo de la desconexión
	 */
	@Override
	public void connectionLost(Throwable cause) {
		System.out.println("\nConnection to broker lost: " + cause.getMessage() + ". Restart the client.");
	}
	
	/**
	 * No se usa: las respuestas ya confirman que la petición ha llegado.
	 *
	 * @param token publicación entregada
	 */
	@Override
	public void deliveryComplete(IMqttDeliveryToken token) {
	}
	
	/**
	 * Entrega una respuesta a la petición que la espera, según su requestId.
	 *
	 * @param payload respuesta en JSON
	 */
	private void handleResponse(String payload) {
		try {
			JsonObject response = JsonParser.parseString(payload).getAsJsonObject();
			String requestId = response.has("requestId") ? response.get("requestId").getAsString() : null;
			CompletableFuture<JsonObject> future = requestId == null ? null : pending.remove(requestId);
			
			if (future != null) {
				future.complete(response);
				
			} else {
				System.out.println("\nUnexpected response: " + payload);
			}
			
		} catch (RuntimeException e) {
			System.out.println("\nInvalid response: " + payload);
		}
	}
	
	/**
	 * Muestra un dato con el formato {@code [S1] temperatura = 25.3 degC}.
	 *
	 * @param payload dato en JSON
	 */
	private static void printData(String payload) {
		try {
			JsonObject d = JsonParser.parseString(payload).getAsJsonObject();
			System.out.println("[S" + d.get("station").getAsInt() + "] "
					+ d.get("name").getAsString() + " = "
					+ d.get("value").getAsString() + " "
					+ d.get("unit").getAsString());
		
		} catch (RuntimeException e) {
			System.out.println(payload);
		}
	}
	
	/**
	 * Envía una petición a una estación y espera su respuesta.
	 *
	 * @param serverId id de la estación
	 * @param op       operación ({@code muestra_valores} o {@code cambia_parametro})
	 * @param params   parámetros de la operación
	 * @return respuesta recibida, o {@code null} si no llega a tiempo
	 * @throws MqttException si no se puede publicar la petición
	 */
	public JsonObject request(int serverId, String op, Map<String, String> params) throws MqttException {
		String requestId = shortId();
		
		JsonObject request = new JsonObject();
		request.addProperty("op", op);
		request.addProperty("requestId", requestId);
		request.addProperty("clientId", clientId);
		request.addProperty("responseTopic", responseTopic);
		
		for (Map.Entry<String, String> p : params.entrySet()) {
			request.addProperty(p.getKey(), p.getValue());
		}
		
		CompletableFuture<JsonObject> future = new CompletableFuture<>();
		pending.put(requestId, future);
		
		try {
			client.publish(topics.control(serverId), request.toString().getBytes(StandardCharsets.UTF_8), QOS_CONTROL, false);
			System.out.println("Request sent: " + request);
			
			return future.get(RESPONSE_TIMEOUT_S, TimeUnit.SECONDS);
			
		} catch (TimeoutException | ExecutionException e) {
			return null;
			
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
			
		} finally {
			pending.remove(requestId);
		}
	}
	
	/**
	 * Genera un identificador corto y aleatorio.
	 *
	 * @return 8 caracteres hexadecimales
	 */
	private static String shortId() {
		return UUID.randomUUID().toString().substring(0, 8);
	}
	
	/**
	 * @return id MQTT con el que se ha conectado el cliente
	 */
	public String getClientId() {
		return clientId;
	}
	
	/**
	 * Activa o desactiva la impresión de los datos recibidos, para que no
	 * se mezclen con el menú.
	 *
	 * @param showData {@code true} para mostrar los datos
	 */
	public void setShowData(boolean showData) {
		this.showData = showData;
	}
	
	// ------------------------------------------------------------------
	// Programa principal
	// ------------------------------------------------------------------

	/**
	 * Arranca el cliente: se conecta, muestra los datos y atiende el menú hasta
	 * que el usuario elige salir. El bróker y el prefijo se leen de
	 * {@code gateway.properties}, igual que en la pasarela.
	 *
	 * @param args no se utilizan
	 */
	public static void main(String[] args) {
		Locale.setDefault(Locale.ENGLISH);
		GatewayConfig config = new GatewayConfig();
		
		MqttConsoleClient mqtt;
		try {
			mqtt = new MqttConsoleClient(config.getMqttBroker(), config.getMqttPrefix(),
					                     config.getMqttClientUser(), config.getMqttClientPassword(),
					                     config.getMqttCa());
			mqtt.connect();
			
		} catch (MqttException | GeneralSecurityException | IOException e) {
			System.out.println("Could not connect to " + config.getMqttBroker() + ": " + e.getMessage()
			+ (e.getCause() != null ? " (" + e.getCause() + ")" : ""));
			return;
		}
		
		System.out.println("Connected to " + config.getMqttBroker() + " as " + mqtt.getClientId());
		System.out.println("Receiving data. Press Enter to open the menu.");
		
		Scanner scanner = new Scanner(System.in);
		while (true) {
			scanner.nextLine();
			mqtt.setShowData(false);
			
			printMenu();
			String input = scanner.nextLine().trim();
			if (input.equals("0")) {
				break;
			}
			
			handleInput(mqtt, input, scanner);
			mqtt.setShowData(true);
		}
		
		mqtt.disconnect();
		scanner.close();
		System.out.println("MQTT client closed.");
	}
	
	/**
	 * Muestra las opciones del menú.
	 */
	private static void printMenu() {
		System.out.println("\n=== MQTT CLIENT MENU ===");
		System.out.println("1. Show values");
		System.out.println("2. Change frequency");
		System.out.println("3. Change encoding (XML/JSON)");
		System.out.println("4. Change units");
		System.out.println("5. Toggle active");
		System.out.println("0. Exit");
		System.out.println("Any other key. Cancel");
		System.out.print("Option: ");
	}
	
	/**
	 * Procesa la opción elegida: pide la estación y los parámetros, envía la
	 * petición y muestra la respuesta.
	 *
	 * @param mqtt    cliente MQTT
	 * @param input   opción elegida
	 * @param scanner lector de la entrada estándar
	 */
	private static void handleInput(MqttConsoleClient mqtt, String input, Scanner scanner) {
		if (!input.matches("[1-5]")) {
			System.out.println("Cancelled.");
			return;
		}

		int serverId = readServerId(scanner);
		if (serverId == -1) {
			return;
		}

		Map<String, String> params = new HashMap<>();
		String op = "cambia_parametro";

		switch (input) {
			case "1":
				op = "muestra_valores";
				break;
				
			case "2":
				System.out.print("Frequency (Hz): ");
				params.put("freq", scanner.nextLine().trim());
				break;
				
			case "3":
				System.out.print("Encoding (XML/JSON): ");
				params.put("encoding", scanner.nextLine().trim());
				break;
				
			case "4":
				System.out.print("Variable name: ");
				params.put("variable", scanner.nextLine().trim());
				System.out.print("New unit (degC, degF, K, hPa, kPa, mmHg, ug/m3, mg/m3, km/h, m/s, kn): ");
				params.put("unit", scanner.nextLine().trim());
				break;
				
			default:
				params.put("toggle", "true");
				break;
		}

		try {
			JsonObject response = mqtt.request(serverId, op, params);
			printResponse(response);
			
		} catch (MqttException e) {
			System.out.println("Could not send request: " + e.getMessage());
		}
	}
	
	/**
	 * Pide al usuario el identificador de la estación.
	 *
	 * @param scanner lector de la entrada estándar
	 * @return identificador entre 1 y 3, o -1 si no es válido
	 */
	private static int readServerId(Scanner scanner) {
		System.out.print("Server ID (1-3): ");
		try {
			int id = Integer.parseInt(scanner.nextLine().trim());
			if (id >= 1 && id <= 3) {
				return id;
			}
		
		} catch (NumberFormatException e) {
			// Se trata igual que un id fuera de rango
		}
		
		System.out.println("Invalid server ID. Cancelled.");
		return -1;
	}
	
	/**
	 * Muestra una respuesta de forma legible.
	 *
	 * @param r respuesta recibida, o {@code null} si no llegó a tiempo
	 */
	private static void printResponse(JsonObject r) {
		if (r == null) {
			System.out.println("\nNo response from gateway (timeout).");
			return;
		}

		if (r.has("error")) {
			System.out.println("\nError: " + r.get("error").getAsString());

		} else if (r.has("response")) {
			JsonObject resp = r.getAsJsonObject("response");
			boolean ok = resp.get("success").getAsBoolean();
			System.out.println("\nResponse: [" + (ok ? "OK" : "FAIL") + "] " + resp.get("description").getAsString());

		} else if (r.has("data")) {
			JsonObject data = r.getAsJsonObject("data");
			System.out.println("\nValues of server " + r.get("server").getAsInt() + ":");
			for (JsonElement e : data.getAsJsonArray("variables")) {
				JsonObject v = e.getAsJsonObject();
				System.out.println(" " + v.get("name").getAsString() + " = "
						+ v.get("value").getAsString() + " " + v.get("unit").getAsString());
			}

		} else {
			System.out.println("\nResponse: " + r);
		}
	}
}