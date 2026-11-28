package pc.gateway.mail;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.Properties;

import javax.activation.DataHandler;
import javax.mail.Address;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Part;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import javax.mail.util.ByteArrayDataSource;

import pc.gateway.GatewayConfig;

/**
 * Envía las respuestas del servicio por SMTP con STARTTLS.
 * <p>
 * Cada respuesta es un mensaje MIME multiparte ({@code multipart/mixed}) con una
 * parte de texto legible y, opcionalmente, un adjunto JSON por estación.
 */
public class MailSender {
	
	/** Tiempo máximo de conexión y de lectura, en milisegundos. */
	private static final int TIMEOUT_MS = 10000;
	
	/** Usuario de la cuenta, que también es el remitente. */
	private final String user;
	
	/** Contraseña de aplicación de la cuenta. */
	private final String password;
	
	/** Sesión de JavaMail. */
	private final Session session;
	
	/**
	 * Crea el emisor a partir de la configuración.
	 *
	 * @param config configuración de la pasarela
	 */
	public MailSender(GatewayConfig config) {
		this.user = config.getMailUser();
		this.password = config.getMailPassword();
		
		Properties props = new Properties();
		
		props.put("mail.smtp.host", config.getMailOutHost());
		props.put("mail.smtp.port", String.valueOf(config.getMailOutPort()));
		props.put("mail.smtp.auth", "true");
		props.put("mail.smtp.starttls.enable", "true");
		props.put("mail.smtp.starttls.required", "true");
		props.put("mail.smtp.ssl.protocols", "TLSv1.2");
		props.put("mail.smtp.connectiontimeout", String.valueOf(TIMEOUT_MS));
		props.put("mail.smtp.timeout", String.valueOf(TIMEOUT_MS));
		
		this.session = Session.getInstance(props);
	}
	
	/**
	 * Envía una respuesta.
	 *
	 * @param to          destinatario
	 * @param inReplyTo   Message-ID del correo al que se responde, o {@code null}
	 * @param subject     asunto
	 * @param text        texto legible del cuerpo
	 * @param attachments adjuntos JSON (nombre de fichero → contenido), o {@code null}
	 * @throws MessagingException si no se puede construir o enviar el mensaje
	 */
	public void send(Address to, String inReplyTo, String subject, String text, Map<String, String> attachments) throws MessagingException {
		MimeMessage msg = new MimeMessage(session);
		msg.setFrom(new InternetAddress(user));
		msg.setRecipient(Message.RecipientType.TO, to);
		msg.setSubject(subject, "UTF-8");
		msg.setSentDate(new Date());
		
		if (inReplyTo != null) {
			msg.setHeader("In-Reply-To", inReplyTo);
			msg.setHeader("References", inReplyTo);
		}
		
		MimeMultipart multipart = new MimeMultipart();
		
		MimeBodyPart textPart = new MimeBodyPart();
		textPart.setText(text, "UTF-8");
		multipart.addBodyPart(textPart);
		
		if (attachments != null) {
			for (Map.Entry<String, String> a : attachments.entrySet()) {
				MimeBodyPart part = new MimeBodyPart();
				ByteArrayDataSource source = new ByteArrayDataSource(a.getValue().getBytes(StandardCharsets.UTF_8), "application/json; charset=UTF-8");
				part.setDataHandler(new DataHandler(source));
				part.setFileName(a.getKey());
				part.setDisposition(Part.ATTACHMENT);
				multipart.addBodyPart(part);
			}
		}
		
		msg.setContent(multipart);
		Transport.send(msg, user, password);
	}
}
