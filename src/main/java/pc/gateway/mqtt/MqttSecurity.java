package pc.gateway.mqtt;

import java.io.FileInputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;

import org.eclipse.paho.client.mqttv3.MqttConnectOptions;

/**
 * Configura la seguridad de una conexión MQTT: autenticación con usuario y
 * contraseña y cifrado TLS.
 * <p>
 * Cada mecanismo se activa solo si está configurado: el usuario si no está vacío,
 * y TLS si la URL del bróker empieza por {@code ssl://}. Así el mismo código sirve
 * para un bróker sin seguridad y para uno protegido.
 */
public final class MqttSecurity {
	
	/** Clase de utilidad: no se instancia. */
	private MqttSecurity() {}
	
	/**
	 * Aplica usuario, contraseña y TLS a las opciones de conexión.
	 *
	 * @param options   opciones de conexión de Paho
	 * @param brokerUrl URL del bróker ({@code tcp://...} o {@code ssl://...})
	 * @param user      usuario, o cadena vacía para conectar sin autenticación
	 * @param password  contraseña del usuario
	 * @param caPath    ruta del certificado de la CA que firmó el del bróker
	 * @throws GeneralSecurityException si no se puede crear el contexto TLS
	 * @throws IOException              si no se puede leer el certificado de la CA
	 */
	public static void configure(MqttConnectOptions options, String brokerUrl, String user, 
			String password, String caPath) throws GeneralSecurityException, IOException {
		
		if (!user.isEmpty()) {
			options.setUserName(user);
			options.setPassword(password.toCharArray());
		}
		
		if (brokerUrl.startsWith("ssl://")) {
			options.setSocketFactory(socketFactory(caPath));
		}
	}
	
	/**
	 * Crea una factoría de sockets TLS que confía únicamente en la CA indicada.
	 *
	 * @param caPath ruta del certificado de la CA en formato PEM
	 * @return factoría de sockets TLS
	 * @throws GeneralSecurityException si no se puede crear el contexto TLS
	 * @throws IOException              si no se puede leer el certificado
	 */
	private static SSLSocketFactory socketFactory(String caPath) throws GeneralSecurityException, IOException {
		KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
		trustStore.load(null, null);
		
		try (FileInputStream in = new FileInputStream(caPath)) {
			trustStore.setCertificateEntry("ca", CertificateFactory.getInstance("X.509").generateCertificate(in));
		}
		
		TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
		tmf.init(trustStore);
		
		SSLContext ctx = SSLContext.getInstance("TLS");
		ctx.init(null, tmf.getTrustManagers(), null);
		
		return ctx.getSocketFactory();
	}
}
