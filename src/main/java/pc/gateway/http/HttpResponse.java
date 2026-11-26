package pc.gateway.http;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Respuesta HTTP/1.1 que construye y envía la pasarela.
 * <p>
 * Guarda el código y la frase de estado, el tipo de contenido, las cabeceras
 * adicionales y el cuerpo. El cuerpo se envía siempre en UTF-8.
 * <p>
 * Adaptada de la clase {@code Respuesta} de la práctica 1, sin la parte de cliente
 * ni las cookies, y con el tipo de contenido configurable para poder devolver JSON.
 */
public class HttpResponse {

	/** Tipo de contenido de las páginas HTML. */
	public static final String TEXT_HTML = "text/html; charset=UTF-8";
	
	/** Tipo de contenido de las respuestas de la API REST. */
	public static final String APPLICATION_JSON = "application/json; charset=UTF-8";
	
	/** Nombre del servidor enviado en la cabecera Server. */
	private static final String SERVER_NAME = "PasarelaCalidadAire/1.0";
	
	/** Código de estado (200, 404...). */
	private final int status;
	
	/** Frase asociada al código de estado ("OK", "Not Found"...). */
	private final String reason;
	
	/** Valor de la cabecera Content-Type. */
	private final String contentType;
	
	/** Cuerpo de la respuesta. */
	private final String body;
	
	/** Cabeceras adicionales de la respuesta. */
	private final Map<String, String> headers = new LinkedHashMap<>();
	
	/**
	 * Crea una respuesta.
	 *
	 * @param status      código de estado
	 * @param reason      frase asociada al código
	 * @param contentType tipo de contenido del cuerpo
	 * @param body        cuerpo de la respuesta
	 */
	public HttpResponse(int status, String reason, String contentType, String body) {
		this.status = status;
		this.reason = reason;
		this.contentType = contentType;
		this.body = body == null ? "" : body;
	}

	/**
	 * Crea una respuesta 200 con una página HTML.
	 *
	 * @param html código HTML de la página
	 * @return la respuesta
	 */
	public static HttpResponse html(String html) {
		return new HttpResponse(200, "OK", TEXT_HTML, html);
	}
	
	/**
	 * Crea una respuesta JSON con el código indicado.
	 *
	 * @param status código de estado
	 * @param reason frase asociada al código
	 * @param json   cuerpo en JSON
	 * @return la respuesta
	 */
	public static HttpResponse json(int status, String reason, String json) {
		return new HttpResponse(status, reason, APPLICATION_JSON, json);
	}
	
	/**
	 * Crea una respuesta de error con una página HTML mínima.
	 *
	 * @param status código de estado de error (400, 404, 405...)
	 * @param reason frase asociada al código
	 * @return la respuesta de error
	 */
	public static HttpResponse error(int status, String reason) {
		return new HttpResponse(status, reason, TEXT_HTML, "<html><body><h1>" + status + " " + reason + "</h1></body></html>");
	}
	
	/**
	 * Añade una cabecera a la respuesta.
	 *
	 * @param name  nombre de la cabecera
	 * @param value valor de la cabecera
	 */
	public void addHeader(String name, String value) {
		headers.put(name, value);
	}
	
	/**
	 * Escribe la respuesta en un flujo de salida.
	 * <p>
	 * Envía la línea de estado, las cabeceras (Connection: close, Date, Server,
	 * Content-Type, Content-Length con el tamaño del cuerpo en bytes UTF-8 y las
	 * adicionales), una línea vacía y el cuerpo.
	 *
	 * @param out flujo en el que se escribe
	 * @throws IOException si falla la escritura
	 */
	public void send(OutputStream out) throws IOException {
		byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
		String date = DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now(ZoneId.of("GMT")));
		
		StringBuilder sb = new StringBuilder();
		sb.append("HTTP/1.1 ").append(status).append(' ').append(reason).append("\r\n");
		sb.append("Connection: close\r\n");
		sb.append("Date: ").append(date).append("\r\n");
		sb.append("Server: ").append(SERVER_NAME).append("\r\n");
		sb.append("Content-Type: ").append(contentType).append("\r\n");
		sb.append("Content-Length: ").append(bytes.length).append("\r\n");
		
		for (Map.Entry<String, String> h : headers.entrySet()) {
			sb.append(h.getKey()).append(": ").append(h.getValue()).append("\r\n");
		}
		
		sb.append("\r\n");
		
		out.write(sb.toString().getBytes(StandardCharsets.ISO_8859_1));
		out.write(bytes);
		out.flush();
	}

	public int getStatus() {
		return status;
	}

	public String getReason() {
		return reason;
	}

	public String getContentType() {
		return contentType;
	}

	public String getBody() {
		return body;
	}
}
