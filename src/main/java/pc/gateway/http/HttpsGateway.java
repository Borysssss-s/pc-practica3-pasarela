package pc.gateway.http;

import java.io.FileInputStream;
import java.net.ServerSocket;
import java.security.KeyStore;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

/**
 * Pasarela HTTPS: igual que {@link HttpGateway} pero con un socket TLS 1.2.
 * <p>
 * Usa el certificado y la clave del servidor de la práctica 1. A diferencia de
 * aquella, no exige certificado de cliente, para que se pueda acceder desde
 * cualquier navegador sin instalar nada.
 */
public class HttpsGateway extends HttpGateway {
	
	/** Ruta del almacén PKCS12 con el certificado y la clave privada. */
	private final String keystorePath;
	
	/** Contraseña del almacén y de la clave. */
	private final String keystorePassword;
	
	/**
	 * Crea la pasarela HTTPS.
	 *
	 * @param port             puerto de escucha
	 * @param router           enrutador que genera las respuestas
	 * @param keystorePath     ruta del almacén PKCS12
	 * @param keystorePassword contraseña del almacén y de la clave
	 */
	public HttpsGateway(int port, Router router, String keystorePath, String keystorePassword) {
		super(port, router);
		this.keystorePath = keystorePath;
		this.keystorePassword = keystorePassword;
	}
	
	/**
	 * Crea un socket TLS 1.2 con el certificado del servidor.
	 *
	 * @return socket de escucha seguro
	 * @throws Exception si no se puede cargar el almacén o crear el contexto SSL
	 */
	@Override
	protected ServerSocket createServerSocket() throws Exception  {
		char[] password = keystorePassword.toCharArray();
		
		KeyStore ks = KeyStore.getInstance("PKCS12");
		try (FileInputStream f = new FileInputStream(keystorePath)) {
			ks.load(f, password);
		}
		
		KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
		kmf.init(ks, password);
		
		SSLContext ctx = SSLContext.getInstance("TLSv1.2");
		ctx.init(kmf.getKeyManagers(), null, null);
		
		return ctx.getServerSocketFactory().createServerSocket(port);
	}
	
	/**
	 * {@inheritDoc}
	 *
	 * @return {@code "HTTPS"}
	 */
	@Override
	protected String getProtocol() {
		return "HTTPS";
	}
}
