package pc.gateway.http;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Map;

import pc.common.model.DistributionMessage;
import pc.common.model.SensorVariable;
import pc.gateway.GatewayConfig;
import pc.gateway.LatestValuesStore;

/**
 * Genera las páginas HTML de la pasarela.
 * <p>
 * Las páginas se construyen dinámicamente en cada petición, de forma que
 * siempre muestran la configuración y los últimos datos actuales.
 */
public final class HtmlPages {
	
	/** Segundos entre recargas automáticas de la página de datos. */
	private static final int REFRESH_SECONDS = 5;
	
	/** Estilos comunes a todas las páginas. */
	private static final String STYLE = 
					"<style>"
					+ "body{font-family:Arial,sans-serif;margin:30px;color:#222}"
					+ "h1{color:#1f3864}h2{color:#2f5496;margin-top:28px}"
					+ "table{border-collapse:collapse;margin-top:8px}"
					+ "th,td{border:1px solid #999;padding:6px 12px;text-align:left}"
					+ "th{background:#d9e2f3}code{background:#f2f2f2;padding:1px 4px}"
					+ ".info{color:#666;font-size:0.9em}"
					+ "</style>";
	
	/** Clase de utilidad: no se instancia. */
	private HtmlPages() {}
	
	/**
	 * Genera la página índice con los puntos de acceso a todos los servicios.
	 *
	 * @param config configuración de la pasarela, de la que se toman puertos, bróker y correo
	 * @return código HTML de la página
	 */
	public static String index(GatewayConfig config) {
		String http = "http://localhost:" + config.getHttpPort();
		String https = "https://localhost:" + config.getHttpsPort();
		String prefix = escape(config.getMqttPrefix());

		StringBuilder sb = new StringBuilder();
		sb.append(header("Pasarela calidad del aire"));
		sb.append("<h1>Pasarela calidad del aire</h1>");
		sb.append("<p>Puntos de acceso a los servicios de la pasarela.</p>");

		sb.append("<h2>HTTP / HTTPS (solo lectura)</h2><ul>");
		sb.append(link(http + "/mostrar_datos.html"));
		sb.append(link(https + "/mostrar_datos.html"));
		sb.append("</ul>");

		sb.append("<h2>API REST (lectura y escritura, JSON)</h2>");
		sb.append("<p>Endpoints del enunciado:</p><ul>");
		sb.append(link(http + "/apirest/muestra_valores"));
		sb.append(link(http + "/apirest/cambia_parametro?srv=1&freq=2"));
		sb.append(link(http + "/apirest/cambia_parametro?srv=1&encoding=JSON"));
		sb.append(link(http + "/apirest/cambia_parametro?srv=1&variable=temperatura&unit=degF"));
		sb.append(link(http + "/apirest/cambia_parametro?srv=1&toggle"));
		sb.append("</ul>");
		sb.append("<p>Endpoints orientados a recursos:</p>");
		sb.append("<table><tr><th>Método</th><th>URL</th><th>Uso</th></tr>");
		sb.append("<tr><td>GET</td><td><a href=\"/apirest/estaciones\">/apirest/estaciones</a></td>"
				+ "<td>Datos de todas las estaciones</td></tr>");
		sb.append("<tr><td>GET</td><td><a href=\"/apirest/estaciones/1\">/apirest/estaciones/N</a></td>"
				+ "<td>Datos de la estación N</td></tr>");
		sb.append("<tr><td>PUT</td><td><code>/apirest/estaciones/N</code></td>"
				+ "<td>Cambia parámetros; cuerpo JSON, p. ej. <code>{\"freq\":2}</code></td></tr>");
		sb.append("</table>");
		
		String jaxrs = "http://localhost:" + config.getJaxrsPort() + "/jaxrs";
		sb.append("<h2>Servicio JAX-RS / Jersey (lectura y escritura, JSON)</h2>");
		sb.append("<p>La misma API orientada a recursos, implementada con JAX-RS en otro puerto:</p>");
		sb.append("<table><tr><th>Método</th><th>URL</th></tr>");
		sb.append("<tr><td>GET</td><td><a href=\"").append(jaxrs).append("/estaciones\">")
		  .append(jaxrs).append("/estaciones</a></td></tr>");
		sb.append("<tr><td>GET</td><td><a href=\"").append(jaxrs).append("/estaciones/1\">")
		  .append(jaxrs).append("/estaciones/N</a></td></tr>");
		sb.append("<tr><td>PUT</td><td><code>").append(jaxrs).append("/estaciones/N</code></td></tr>");
		sb.append("</table>");

		sb.append("<h2>MQTT (lectura y escritura, JSON)</h2>");
		sb.append("<p>Bróker: <code>").append(escape(config.getMqttBroker())).append("</code></p>");
		sb.append("<table><tr><th>Topic</th><th>Uso</th></tr>");
		sb.append(row("<code>" + prefix + "/sN/#</code>", "Todos los datos de la estación N"));
		sb.append(row("<code>" + prefix + "/sN/&lt;variable&gt;</code>", "Una variable concreta (retenido)"));
		sb.append(row("<code>" + prefix + "/sN/control</code>", "Peticiones de control"));
		sb.append(row("<code>" + prefix + "/sN/estado</code>", "Respuestas y estado"));
		sb.append(row("<code>" + prefix + "/clientes/&lt;id&gt;/respuesta</code>", "Respuestas privadas de cada cliente"));
		sb.append("</table>");
		
		if (!config.getMqttUser().isEmpty()) {
			sb.append("<p>Conexión con TLS y usuario/contraseña.</p>");
		}

		sb.append("<h2>Correo (solo lectura)</h2>");
		sb.append("<p>Enviar un correo a <code>").append(escape(config.getMailUser()))
		  .append("</code> con el asunto:</p><ul>");
		sb.append("<li><code>PPC-METEO PETICION muestra_valores</code>: todas las estaciones</li>");
		sb.append("<li><code>PPC-METEO PETICION muestra_valores N</code>: solo la estación N</li>");
		sb.append("</ul>");
		
		sb.append(footer());
		return sb.toString();
	}
	
	/**
	 * Genera la página con los últimos datos recibidos de cada estación.
	 * La página se recarga sola cada pocos segundos.
	 *
	 * @param store almacén de últimos valores
	 * @return código HTML de la página
	 */
	public static String data(LatestValuesStore store) {
		Map<Integer, DistributionMessage> all = store.getAll();
		SimpleDateFormat fmt = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");

		StringBuilder sb = new StringBuilder();
		sb.append("<!DOCTYPE html><html lang=\"es\"><head><meta charset=\"UTF-8\">");
		sb.append("<meta http-equiv=\"refresh\" content=\"").append(REFRESH_SECONDS).append("\">");
		sb.append("<title>Datos de las estaciones</title>").append(STYLE).append("</head><body>");

		sb.append("<h1>Últimos datos de las estaciones</h1>");
		sb.append("<p class=\"info\">Generado el ").append(fmt.format(new Date()));
		sb.append(" · se actualiza cada ").append(REFRESH_SECONDS).append(" s</p>");

		if (all.isEmpty()) {
			sb.append("<p>Todavía no se ha recibido ningún dato.</p>");
		}

		for (DistributionMessage msg : all.values()) {
			sb.append("<h2>Estación ").append(msg.getServerId()).append("</h2>");
			sb.append("<p class=\"info\">Recibido: ").append(fmt.format(new Date(msg.getTimestamp()))).append("</p>");
			sb.append("<table><tr><th>Variable</th><th>Valor</th><th>Unidad</th></tr>");
			for (SensorVariable v : msg.getVariables()) {
				sb.append("<tr><td>").append(escape(v.getName()))
				  .append("</td><td>").append(v.getValue())
				  .append("</td><td>").append(escape(String.valueOf(v.getUnit())))
				  .append("</td></tr>");
			}
			sb.append("</table>");
		}

		sb.append("<p><a href=\"/index.html\">Volver al índice</a></p>");
		sb.append(footer());
		return sb.toString();
	}

	/**
	 * Cabecera HTML común con título y estilos.
	 *
	 * @param title título de la página
	 * @return inicio del documento HTML
	 */
	private static String header(String title) {
		return "<!DOCTYPE html><html lang=\"es\"><head><meta charset=\"UTF-8\"><title>"
				+ escape(title) + "</title>" + STYLE + "</head><body>";
	}

	/**
	 * Cierre común del documento HTML.
	 *
	 * @return final del documento HTML
	 */
	private static String footer() {
		return "</body></html>";
	}

	/**
	 * Elemento de lista con un enlace cuyo texto es la propia URL.
	 *
	 * @param url dirección del enlace
	 * @return elemento {@code <li>} con el enlace
	 */
	private static String link(String url) {
		String u = escape(url);
		return "<li><a href=\"" + u + "\">" + u + "</a></li>";
	}

	/**
	 * Fila de una tabla de dos columnas. El contenido se inserta tal cual.
	 *
	 * @param a contenido de la primera celda
	 * @param b contenido de la segunda celda
	 * @return fila {@code <tr>}
	 */
	private static String row(String a, String b) {
		return "<tr><td>" + a + "</td><td>" + b + "</td></tr>";
	}

	/**
	 * Escapa los caracteres especiales de HTML para insertar texto de forma segura.
	 *
	 * @param s texto original
	 * @return texto escapado
	 */
	private static String escape(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}
}
