package pc.gateway.mqtt;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import pc.common.model.ControlResponse;
import pc.common.model.DistributionMessage;
import pc.common.model.SensorVariable;
import pc.gateway.ControlService;
import pc.gateway.DataListener;
import pc.gateway.GatewayConfig;
import pc.gateway.LatestValuesStore;

/**
 * Acceso MQTT de la pasarela, de lectura y escritura, a través de un bróker externo.
 * <p>
 * Publica cada variable recibida de las estaciones en su propio topic como mensaje
 * retenido, para que un cliente que se conecte reciba enseguida el último valor.
 * <p>
 * Atiende las peticiones que llegan a {@code prefijo/+/control} con QoS 1. Cada
 * petición es un JSON con {@code op} ({@code muestra_valores} o {@code cambia_parametro}),
 * {@code requestId}, {@code clientId} y, opcionalmente, {@code responseTopic}. La
 * respuesta se publica con QoS 1 en ese topic o, si no se indica, en
 * {@code prefijo/sN/estado}, e incluye el mismo {@code requestId} y {@code clientId}.
 * <p>
 * Las peticiones se procesan en un hilo propio, porque un control puede tardar
 * varios segundos y no debe bloquear la recepción de mensajes del bróker.
 */
public class MqttGateway implements DataListener, MqttCallbackExtended {
	
	private static final Logger LOGGER = Logger.getLogger(MqttGateway.class.getName());
	
	/** QoS de los datos: se envían a menudo y basta con el último. */
	private static final int QOS_DATA = 0;
	
	/** QoS de peticiones y respuestas, como pide el enunciado. */
	private static final int QOS_CONTROL = 1;
	
	/** Serializador JSON. */
	private static final Gson GSON = new Gson();
	
	/** Campos de la petición que no son parámetros del control. */
	private static final String[] META_FIELDS = {"op", "requestId", "clientId", "responseTopic"};
	
	/** URL del bróker. */
	private final String brokerUrl;
	
	/** Identificador único de la pasarela en el bróker. */
	private final String mqttClientId;
	
	/** Usuario de la pasarela en el bróker, o vacío si no hay autenticación. */
	private final String user;
	
	/** Contraseña de la pasarela en el bróker. */
	private final String password;
	
	/** Certificado de la CA para la conexión TLS. */
	private final String caPath;
	
	/** Generador de topics. */
	private final MqttTopics topics;
	
	/** Servicio de control de los servidores. */
	private final ControlService control;
	
	/** Almacén de últimos valores. */
	private final LatestValuesStore store;
	
	/** Hilo en el que se procesan las peticiones, de una en una. */
	private final ExecutorService requests = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "mqtt-requests");
		t.setDaemon(true);
		return t;
	});
	
	/** Cliente MQTT; es {@code null} hasta que se llama a {@link #start()}. */
	private volatile MqttClient client;
	
	/**
	 * Crea la pasarela MQTT.
	 *
	 * @param config   configuración de la pasarela (bróker, prefijo, credenciales y CA)
	 * @param control  servicio de control de los servidores
	 * @param store    almacén de últimos valores
	 * @param clientId identificador del cliente, usado para formar el id MQTT único
	 */
	public MqttGateway(GatewayConfig config, ControlService control, LatestValuesStore store, String clientId) {
		this.brokerUrl = config.getMqttBroker();
		this.topics = new MqttTopics(config.getMqttPrefix());
		this.mqttClientId = "pasarela-" + clientId;
		this.control = control;
		this.store = store;
		this.user = config.getMqttUser();
		this.password = config.getMqttPassword();
		this.caPath = config.getMqttCa();
	}
	
	/**
	 * Se conecta al bróker. Si no está disponible, se registra un aviso y la
	 * pasarela sigue funcionando sin acceso MQTT.
	 */
	public void start() {
		try {
			client = new MqttClient(brokerUrl, mqttClientId, new MemoryPersistence());
			client.setCallback(this);
			
			MqttConnectOptions options = new MqttConnectOptions();
			options.setCleanSession(true);
			options.setAutomaticReconnect(true);
			options.setConnectionTimeout(5);
			
			MqttSecurity.configure(options, brokerUrl, user, password, caPath);
			
			client.connect(options);
			
		} catch (MqttException | GeneralSecurityException | IOException e) {
			LOGGER.warning("[MQTT] Could not connect to " + brokerUrl + ": " + e.getMessage() + ". MQTT access disabled");
		}
	}
	
	/**
	 * Se desconecta del bróker y detiene el hilo de peticiones.
	 */
	public void stop() {
		requests.shutdownNow();
		try {
			if (client != null) {
				if (client.isConnected()) {
					client.disconnect();
				}
				
				client.close();
			}
		} catch (MqttException e) {
			// Se ignora: la pasarela se está cerrando
		}
	}
	
	/**
	 * Al conectar o reconectar, se suscribe al topic de peticiones. La suscripción
	 * se hace en el hilo de peticiones para no bloquear el hilo de Paho.
	 *
	 * @param reconnect {@code true} si es una reconexión automática
	 * @param serverURI dirección del bróker
	 */
	@Override
	public void connectComplete(boolean reconnect, String serverURI) {
		requests.submit(() -> {
			try {
				client.subscribe(topics.allControl(), QOS_CONTROL);
				LOGGER.info("[MQTT] Connected to " + serverURI + ", listening on " + topics.allControl());
				
			} catch (MqttException e) {
				LOGGER.warning("[MQTT] Could not subscribe to " + topics.allControl() + ": " + e.getMessage());
			}
		});
	}
	
	/**
	 * Avisa de que se ha perdido la conexión. Paho reconecta solo y, al volver,
	 * {@link #connectComplete(boolean, String)} renueva la suscripción.
	 *
	 * @param cause motivo de la desconexión
	 */
	@Override
	public void connectionLost(Throwable cause) {
		LOGGER.warning("[MQTT] Connection lost (" + cause.getMessage() + "), reconnecting...");
	}
	
	/**
	 * No se usa: la pasarela no necesita saber cuándo se ha entregado cada publicación.
	 *
	 * @param token publicación entregada
	 */
	@Override
	public void deliveryComplete(IMqttDeliveryToken token) {
	}
	
	/**
	 * Publica cada variable del mensaje en su topic como mensaje retenido.
	 *
	 * @param msg último mensaje recibido de una estación
	 */
	@Override
	public void onData(DistributionMessage msg) {
		if (client == null || !client.isConnected()) {
			return;
		}
		
		for (SensorVariable v : msg.getVariables()) {
			JsonObject json = new JsonObject();
			json.addProperty("station", msg.getServerId());
			json.addProperty("name", v.getName());
			json.addProperty("value", v.getValue());
			json.addProperty("unit", String.valueOf(v.getUnit()));
			json.addProperty("timestamp", msg.getTimestamp());
			
			publish(topics.data(msg.getServerId(), v.getName()), json.toString(), QOS_DATA, true);
		}
	}
	
	/**
	 * Recibe una petición y la encola para procesarla en el hilo de peticiones.
	 * Las peticiones retenidas se ignoran, porque se volverían a ejecutar en cada conexión.
	 *
	 * @param topic   topic de control en el que ha llegado
	 * @param message petición en JSON
	 */
	@Override
	public void messageArrived(String topic, MqttMessage message) {
		if (message.isRetained()) {
			LOGGER.warning("[MQTT] Ignoring retained request on " + topic);
			return;
		}
		
		String payload = new String(message.getPayload(), StandardCharsets.UTF_8);
		requests.submit(() -> handleRequest(topic, payload));
	}
	
	/**
	 * Procesa una petición y publica su respuesta. Cualquier error se devuelve en
	 * el campo {@code error} de la respuesta.
	 *
	 * @param topic   topic en el que llegó la petición
	 * @param payload contenido de la petición
	 */
	private void handleRequest(String topic, String payload) {
		LOGGER.info("[MQTT] Request on " + topic + ": " + payload);
		
		JsonObject reply = new JsonObject();
		String replyTopic = null;
		
		try {
			int serverId = topics.serverIdFromTopic(topic);
			replyTopic = topics.status(serverId);
			
			JsonObject request = parseObject(payload);
			copyField(request, reply, "requestId");
			copyField(request, reply, "clientId");
			if (request.has("responseTopic")) {
				replyTopic = request.get("responseTopic").getAsString();
			}
			
			String op = request.has("op") ? request.get("op").getAsString() : "";
			reply.addProperty("server", serverId);
			reply.addProperty("op", op);
			
			switch (op) {
				case "muestra_valores":
					DistributionMessage msg = store.get(serverId);
					if (msg == null) {
						throw new IllegalArgumentException("No data received yet from server " + serverId);
					}
					
					reply.add("data", GSON.toJsonTree(msg));
					break;
					
				case "cambia_parametro":
					ControlResponse response = control.execute(serverId, toParams(request));
					reply.add("response", GSON.toJsonTree(response));
					break;
					
				default:
					throw new IllegalArgumentException("Unknown op '" + op + "' (use muestra_valores or cambia_parametro)");
			}
			
		} catch (RuntimeException e) {
			reply.addProperty("error", e.getMessage());
		}
		
		if (replyTopic == null) {
			LOGGER.warning("[MQTT] Cannot reply to request on invalid topic " + topic);
			return;
		}
		
		publish(replyTopic, reply.toString(), QOS_CONTROL, false);
		LOGGER.info("[MQTT] Reply on " + replyTopic + ": " + reply);
	}
	
	/**
	 * Analiza el contenido de una petición como objeto JSON.
	 *
	 * @param payload texto recibido
	 * @return objeto JSON
	 * @throws IllegalArgumentException si no es un objeto JSON válido
	 */
	private static JsonObject parseObject(String payload) {
		try {
			JsonElement element = JsonParser.parseString(payload);
			if (!element.isJsonObject()) {
				throw new IllegalArgumentException("Request must be a JSON object");
			}
			
			return element.getAsJsonObject();
			
		} catch (JsonParseException e) {
			throw new IllegalArgumentException("Invalid JSON");
		}
	}
	
	/**
	 * Convierte los campos de la petición, salvo los de control, en parámetros de texto.
	 *
	 * @param request petición recibida
	 * @return parámetros para el {@link ControlService}
	 */
	private static Map<String, String> toParams(JsonObject request) {
		Map<String, String> params = new HashMap<>();
		
		for (Map.Entry<String, JsonElement> e : request.entrySet()) {
			if (isMeta(e.getKey())) {
				continue;
			}
			
			JsonElement value = e.getValue();
			params.put(e.getKey(), value.isJsonPrimitive() ? value.getAsString() : value.toString());
		}
		
		return params;
	}
	
	/**
	 * Indica si un campo de la petición es de control y no un parámetro.
	 *
	 * @param key nombre del campo
	 * @return {@code true} si es op, requestId, clientId o responseTopic
	 */
	private static boolean isMeta(String key) {
		for (String meta : META_FIELDS) {
			if (meta.equals(key)) {
				return true;
			}
		}
		
		return false;
	}
	
	/**
	 * Copia un campo de un objeto JSON a otro si existe.
	 *
	 * @param from  objeto de origen
	 * @param to    objeto de destino
	 * @param field nombre del campo
	 */
	private static void copyField(JsonObject from, JsonObject to, String field) {
		if (from.has(field)) {
			to.add(field, from.get(field));
		}
	}
	
	/**
	 * Publica un mensaje. Si falla, se registra sin interrumpir a quien llama.
	 *
	 * @param topic    topic de destino
	 * @param payload  contenido
	 * @param qos      calidad de servicio
	 * @param retained si el bróker debe retenerlo
	 */
	private void publish(String topic, String payload, int qos, boolean retained) {
		try {
			client.publish(topic, payload.getBytes(StandardCharsets.UTF_8), qos, retained);
			
		} catch (MqttException e) {
			LOGGER.fine("[MQTT] Could not publish on " + topic + ": " + e.getMessage());
		}
	}
}