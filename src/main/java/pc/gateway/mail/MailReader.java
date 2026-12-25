package pc.gateway.mail;

import java.util.HashSet;
import java.util.Properties;
import java.util.Set;
import java.util.function.Consumer;

import javax.mail.Flags;
import javax.mail.Folder;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Session;
import javax.mail.Store;
import javax.mail.search.FlagTerm;

import pc.gateway.GatewayConfig;

/**
 * Lee los correos nuevos del buzón del servicio por IMAP o POP3, sobre SSL.
 * <p>
 * Para no procesar dos veces el mismo mensaje:
 * <ul>
 * <li>Con IMAP se buscan los mensajes no leídos y se marcan como leídos.</li>
 * <li>Con POP3, que no guarda marcas, se recuerdan los {@code Message-ID} ya vistos.
 * En la primera lectura solo se registran los mensajes existentes, para no
 * responder a peticiones antiguas cada vez que arranca la pasarela.</li>
 * </ul>
 */
public class MailReader {
	
	/** Tiempo máximo de conexión y de lectura, en milisegundos. */
	private static final int TIMEOUT_MS = 10000;
	
	/** Protocolo de lectura: "imap" o "pop3". */
	private final String protocol;
	
	/** Servidor de correo entrante. */
	private final String host;
	
	/** Puerto del servidor de correo entrante. */
	private final int port;
	
	/** Usuario del buzón. */
	private final String user;
	
	/** Contraseña de aplicación del buzón. */
	private final String password;
	
	/** Sesión de JavaMail. */
	private final Session session;
	
	/** Message-ID de los mensajes ya vistos (solo POP3). */
	private final Set<String> seenIds = new HashSet<>();
	
	/** Indica si aún no se ha hecho ninguna lectura (solo POP3). */
	private boolean firstRead = true;
	
	/**
	 * Crea el lector a partir de la configuración.
	 *
	 * @param config configuración de la pasarela
	 * @throws IllegalArgumentException si el protocolo no es imap ni pop3
	 */
	public MailReader(GatewayConfig config) {
		String p = config.getMailProtocol().toLowerCase();
		if (!p.equals("imap") && !p.equals("pop3")) {
			throw new IllegalArgumentException("mail.protocol must be imap or pop3: " + p);
		}
		
		this.protocol = p;
		this.host = config.getMailInHost();
		this.port = config.getMailInPort();
		this.user = config.getMailUser();
		this.password = config.getMailPassword();
		
		String store = protocol + "s";
		Properties props = new Properties();
		props.put("mail.store.protocol", store);
		props.put("mail." + store + ".connectiontimeout", String.valueOf(TIMEOUT_MS));
		props.put("mail." + store + ".timeout", String.valueOf(TIMEOUT_MS));
		props.put("mail." + store + ".ssl.protocols", "TLSv1.2");
		this.session = Session.getInstance(props);
	}
	
	/**
	 * Se conecta al buzón, entrega cada mensaje nuevo al manejador y cierra la conexión.
	 *
	 * @param handler código que procesa cada mensaje nuevo
	 * @return número de mensajes nuevos procesados
	 * @throws MessagingException si falla la conexión o la lectura del buzón
	 */
	public int readNew(Consumer<Message> handler) throws MessagingException {
		Store store = session.getStore(protocol + "s");
		store.connect(host, port, user, password);
		
		try {
			Folder inbox = store.getFolder("INBOX");
			inbox.open(Folder.READ_WRITE);
			
			try {
				return protocol.equals("imap") ? readImap(inbox, handler) : readPop3(inbox, handler);
				
			} finally {
				inbox.close(false);
			}
		
		} finally {
			store.close();
		}
	}
	
	/**
	 * Procesa los mensajes no leídos y los marca como leídos. Se marcan antes de
	 * procesarlos para que un mensaje que provoque un error no se repita sin fin.
	 *
	 * @param inbox   bandeja de entrada abierta
	 * @param handler manejador de cada mensaje
	 * @return número de mensajes procesados
	 * @throws MessagingException si falla la búsqueda o el marcado
	 */
	private int readImap(Folder inbox, Consumer<Message> handler) throws MessagingException {
		Message[] unseen = inbox.search(new FlagTerm(new Flags(Flags.Flag.SEEN), false));
		
		for (Message m : unseen) {
			m.setFlag(Flags.Flag.SEEN, true);
			handler.accept(m);
		}
		
		return unseen.length;
	}
	
	/**
	 * Procesa los mensajes cuyo Message-ID no se ha visto antes.
	 *
	 * @param inbox   bandeja de entrada abierta
	 * @param handler manejador de cada mensaje
	 * @return número de mensajes procesados
	 * @throws MessagingException si falla la lectura
	 */
	private int readPop3(Folder inbox, Consumer<Message> handler) throws MessagingException {
		int count = 0;
		for (Message m : inbox.getMessages()) {
			String[] ids = m.getHeader("Message-ID");
			
			if (ids == null || ids.length == 0 || !seenIds.add(ids[0])) {
				continue;
			}
			
			if (!firstRead) {
				handler.accept(m);
				count++;
			}
		}
		
		firstRead = false;
		return count;
	}
	
	/**
	 * Devuelve el protocolo de lectura configurado.
	 *
	 * @return {@code imap} o {@code pop3}
	 */
	public String getProtocol() {
		return protocol;
	}
}
