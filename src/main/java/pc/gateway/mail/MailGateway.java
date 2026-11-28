package pc.gateway.mail;

import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Logger;

import javax.mail.Address;
import javax.mail.Message;
import javax.mail.MessagingException;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import pc.common.model.DistributionMessage;
import pc.common.model.SensorVariable;
import pc.gateway.GatewayConfig;
import pc.gateway.LatestValuesStore;

/**
 * Acceso por correo de la pasarela, de solo lectura.
 * <p>
 * Revisa periódicamente el buzón del servicio. A cada petición válida le responde
 * con los últimos datos en texto legible y un adjunto JSON por estación. Los correos
 * que no son peticiones, incluidas las propias respuestas del servicio, se ignoran.
 */
public class MailGateway extends Thread {
	
	private static final Logger LOGGER = Logger.getLogger(MailGateway.class.getName());
	
	/** Serializador de los adjuntos, con formato legible. */
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	
	/** Lector del buzón. */
	private final MailReader reader;
	
	/** Emisor de las respuestas. */
	private final MailSender mailSender;
	
	/** Almacén de últimos valores. */
	private final LatestValuesStore store;
	
	/** Dirección del servicio. */
	private final String account;
	
	/** Intervalo entre revisiones del buzón, en milisegundos. */
	private final long pollMillis;
	
	/** Indica si hay usuario y contraseña configurados. */
	private final boolean configured;
	
	/** Se pone a {@code false} para detener el hilo. */
	private volatile boolean running = true;
	
	/**
	 * Crea la pasarela de correo.
	 *
	 * @param config configuración de la pasarela
	 * @param store  almacén de últimos valores
	 */
	public MailGateway(GatewayConfig config, LatestValuesStore store) {
		super("mail-gateway");
		this.reader = new MailReader(config);
		this.mailSender = new MailSender(config);
		this.store = store;
		this.account = config.getMailUser();
		this.pollMillis = config.getMailPollSeconds() * 1000L;
		this.configured = !account.isEmpty() && !config.getMailPassword().isEmpty();
	}
	
	/**
	 * Revisa el buzón cada {@code mail.poll.seconds} segundos hasta que se llama a
	 * {@link #shutdown()}. Si no hay cuenta configurada, termina sin hacer nada.
	 */
	@Override
	public void run() {
		if (!configured) {
			LOGGER.warning("[MAIL] No email account configured, mail access disabled");
			return;
		}
		
		LOGGER.info("[MAIL] Checking " + account + " via " + reader.getProtocol().toUpperCase() + " every " + pollMillis / 1000 + " s");
		
		while (running) {
			try {
				reader.readNew(this::handle);
				
			} catch (MessagingException e) {
				LOGGER.warning("[MAIL] Error reading mailbox: " + e.getMessage());
			}
			
			try {
				Thread.sleep(pollMillis);
				
			} catch (InterruptedException e) {
				break;
			}
		}
	}
	
	/**
	 * Detiene la revisión del buzón.
	 */
	public void shutdown() {
		running = false;
		interrupt();
	}
	
	/**
	 * Procesa un correo: si es una petición válida responde con los datos y, si
	 * está mal formada, responde con un mensaje de ayuda.
	 *
	 * @param m correo recibido
	 */
	private void handle(Message m) {
		try {
			String subject = m.getSubject();
			
			MailRequest request;
			
			try {
				request = MailRequest.parse(subject);
				
			} catch (IllegalArgumentException e) {
				reply(m, "error", errorText(e.getMessage()), null);
				return;
			}
			
			if (request == null) {
				LOGGER.fine("[MAIL] Ignoring message: " + subject);
				return;
			}
			
			LOGGER.info("[MAIL] Request: " + subject);
			
			if (!MailRequest.SHOW_VALUES.equals(request.getOp())) {
				reply(m, request.getOp(), errorText("Unknown operation: " + request.getOp()), null);
				return;
			}
			
			Map<Integer, DistributionMessage> data = select(request.getServerId());
			if (data.isEmpty()) {
				String problem = request.getServerId() == MailRequest.ALL_STATIONS
						? "No data received yet."
						: "No data from station " + request.getServerId() + ".";
				reply(m, request.getOp(), errorText(problem), null);
				return;
			}
			
			reply(m, request.getOp(), dataText(data), attachments(data));
			
		} catch (MessagingException e) {
			LOGGER.warning("[MAIL] Could not handle message: " + e.getMessage());
		}
	}
	
	/**
	 * Responde a un correo, a su dirección Reply-To o, si no tiene, a su remitente.
	 *
	 * @param original    correo al que se responde
	 * @param op          operación respondida, usada en el asunto
	 * @param text        texto del cuerpo
	 * @param attachments adjuntos, o {@code null}
	 * @throws MessagingException si no se puede enviar la respuesta
	 */
	private void reply(Message original, String op, String text, Map<String, String> attachments) throws MessagingException {
		Address[] to = original.getReplyTo();
		if (to == null || to.length == 0) {
			LOGGER.warning("[MAIL] Message without sender, cannot reply");
			return;
		}
		
		String[] ids = original.getHeader("Message-ID");
		String inReplyTo = ids != null && ids.length > 0 ? ids[0] : null;
		
		mailSender.send(to[0], inReplyTo, MailRequest.responseSubject(op), text, attachments);
		LOGGER.info("[MAIL] Reply sent to " + to[0]);
	}
	
	/**
	 * Obtiene los datos solicitados del almacén.
	 *
	 * @param serverId estación, o {@link MailRequest#ALL_STATIONS}
	 * @return mapa id → último mensaje; vacío si no hay datos
	 */
	private Map<Integer, DistributionMessage> select(int serverId) {
		if (serverId == MailRequest.ALL_STATIONS) {
			return store.getAll();
		}
		
		DistributionMessage msg = store.get(serverId);
		return msg == null ? Collections.<Integer, DistributionMessage> emptyMap()
				: Collections.singletonMap(serverId, msg);
	}
	
	/**
	 * Genera el texto legible con los datos de las estaciones.
	 *
	 * @param data datos a mostrar
	 * @return texto del cuerpo
	 */
	private static String dataText(Map<Integer, DistributionMessage> data) {
		SimpleDateFormat fmt = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
		StringBuilder sb = new StringBuilder("Latest data from the air quality service\n\n");
		
		for (DistributionMessage msg : data.values()) {
			sb.append("Station ").append(msg.getServerId())
			  .append(" (received ").append(fmt.format(new Date(msg.getTimestamp()))).append(")\n");
			for (SensorVariable v : msg.getVariables()) {
				sb.append(String.format("  %-12s %10s %s%n", v.getName(), v.getValue(), v.getUnit()));
			}
			sb.append('\n');
		}
		
		sb.append("One JSON file per station is attached with the full data.\n");
		return sb.toString();
	}
	
	/**
	 * Genera un adjunto JSON por estación.
	 *
	 * @param data datos a adjuntar
	 * @return mapa nombre de fichero → contenido JSON
	 */
	private static Map<String, String> attachments(Map<Integer, DistributionMessage> data) {
		Map<String, String> files = new LinkedHashMap<>();
		for (DistributionMessage msg : data.values()) {
			files.put("estacion" + msg.getServerId() + ".json", GSON.toJson(msg));
		}
		
		return files;
	}
	
	/**
	 * Genera el texto de una respuesta de error con las instrucciones de uso.
	 *
	 * @param problem descripción del problema
	 * @return texto del cuerpo
	 */
	private String errorText(String problem) {
		return problem + "\n\n"
				+ "Usage: send an email to " + account + " with one of these subjects:\n\n"
				+ "  " + MailRequest.TAG + " " + MailRequest.REQUEST + " " + MailRequest.SHOW_VALUES + "\n"
				+ "      data from all stations\n\n"
				+ "  " + MailRequest.TAG + " " + MailRequest.REQUEST + " " + MailRequest.SHOW_VALUES + " N\n"
				+ "      data from station N (1-3)\n";
	}
}
