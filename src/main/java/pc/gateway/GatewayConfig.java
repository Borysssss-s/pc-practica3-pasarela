package pc.gateway;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.logging.Logger;

/**
 *  Configuración de la pasarela, leída de {@code gateway.properties} en el classpath.
 *  <p>
 *  Si el fichero no existe o falta alguna clave, se usan valores por defecto
 *  para que la pasarela pueda arrancar igualmente.
 */
public class GatewayConfig {
	
	private static final Logger LOGGER = Logger.getLogger(GatewayConfig.class.getName());
	
	/** Ruta del fichero de configuración dentro del classpath. */
	private static final String FILE = "/gateway.properties";
	
	/** Propiedades cargadas del fichero. */
	private final Properties props = new Properties();
	
	/**
	 *  Carga la configuración. Si no se encuentra el fichero, se registra un aviso
	 *  y se trabaja con los valores por defecto.
	 */
	public GatewayConfig() {
		try (InputStream in = GatewayConfig.class.getResourceAsStream(FILE)) {
			if (in == null) {
				LOGGER.warning("gateway.properties not found, using defaults");
				return;
			}
			
			props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
			
		} catch (IOException e) {
			LOGGER.warning("Error reading gateway.properties, using defaults: " + e.getMessage());
		}
	}
	
	/**
	 *  Devuelve el valor de una clave de texto.
	 *  
	 *  @param key clave
	 *  @param def valor por defecto si la clave no existe
	 *  @return valor sin espacios a los lados
	 */
	private String get(String key, String def) {
		return props.getProperty(key, def).trim();
	}
	
	/**
	 *  Devuelve el valor de una clave numérica.
	 *  
	 *  @param key clave
	 *  @param def valor por defecto si la clave no existe o no es un número
	 *  @return valor entero
	 */
	private int getInt(String key, int def) {
		String value = props.getProperty(key);
		if (value == null) {
			return def;
		}
		
		try {
			return Integer.parseInt(value.trim());
			
		} catch (NumberFormatException e) {
			LOGGER.warning("Invalid value for " + key + ": " + value + ", using " + def);
			return def;
		}
	}
	
	// HTTP / HTTPS
	
	public int getHttpPort() {
		return getInt("http.port", 8080);
	}
	
	public int getHttpsPort() {
		return getInt("https.port", 8443);
	}
	
	public String getKeystorePath() {
		return get("https.keystore", "cert/server.pfx");
	}
	
	public String getKeystorePassword() {
		return get("https.keystore.password", "");
	}
	
	public int getJaxrsPort() {
		return getInt("jaxrs.port", 8090);
	}
	
	// Servidores UDP
	
	public String getServersHost() {
		return get("servers.host", "127.0.0.1");
	}

	public int getControlBasePort() {
		return getInt("servers.control.baseport", 9877);
	}
	
	// MQTT
	
	public String getMqttBroker() {
		return get("mqtt.broker", "tcp://localhost:1883");
	}

	public String getMqttPrefix() {
		return get("mqtt.prefix", "ppc/meteo");
	}
	
	public String getMqttCa() {
		return get("mqtt.ca", "cert/cacert.pem");
	}
	
	public String getMqttUser() {
		return get("mqtt.user", "");
	}
	
	public String getMqttPassword() {
		return get("mqtt.password", "");
	}
	
	public String getMqttClientUser() {
		return get("mqtt.client.user", "");
	}
	
	public String getMqttClientPassword() {
		return get("mqtt.client.password", "");
	}
	
	// Correo
	
	public String getMailProtocol() {
		return get("mail.protocol", "imap");
	}

	public String getMailInHost() {
		return get("mail.in.host", "");
	}

	public int getMailInPort() {
		return getInt("mail.in.port", 993);
	}

	public String getMailOutHost() {
		return get("mail.out.host", "");
	}

	public int getMailOutPort() {
		return getInt("mail.out.port", 587);
	}

	public String getMailUser() {
		return get("mail.user", "");
	}

	public String getMailPassword() {
		return get("mail.password", "");
	}

	public int getMailPollSeconds() {
		return getInt("mail.poll.seconds", 15);
	}
}
