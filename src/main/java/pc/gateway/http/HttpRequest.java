package pc.gateway.http;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Petición HTTP/1.1 recibida por la pasarela.
 * <p>
 * Guarda la línea de petición (método, destino y versión), las cabeceras con el
 * nombre en minúsculas y el cuerpo. Permite obtener la ruta sin la cadena de
 * consulta y los parámetros ya decodificados.
 * <p>
 * Adaptada de la clase {@code Peticion} de la práctica 1, sin la parte de cliente.
 */
public class HttpRequest {
	
	/** Tamaño máximo admitido para el cuerpo, en caracteres. */
	private static final int MAX_BODY = 65536;
	
	/** Método HTTP (GET, POST...). */
	private String method;
	
	/** Destino de la petición: la ruta y, si la hay, la cadena de consulta. */
	private String target;
	
	/** Versión del protocolo (por ejemplo "HTTP/1.1"). */
	private String version;
	
	/** Cabeceras de la petición, con el nombre en minúsculas. */
	private final Map<String, String> headers = new LinkedHashMap<>();
	
	/** Cuerpo de la petición (vacío si no lleva). */
	private String body = "";
	
	/** Parámetros de la consulta y del cuerpo, ya decodificados. Se calculan la primera vez que se piden. */
	private Map<String, String> parameters;
	
	/** Solo se crean peticiones leyéndolas de un flujo con {@link #read(BufferedReader)}. */
	private HttpRequest() {}
	
	/**
	 * Lee una petición completa de un flujo de entrada.
	 * <p>
	 * Lee la línea de petición, las cabeceras hasta la línea vacía y, si hay
	 * {@code Content-Length}, el cuerpo con exactamente esa longitud. El flujo debe
	 * leerse en ISO-8859-1 para que cada carácter corresponda a un byte.
	 *
	 * @param in flujo del que se lee la petición
	 * @return la petición leída, o {@code null} si el flujo está cerrado y no hay datos
	 * @throws IOException si falla la lectura
	 * @throws IllegalArgumentException si la petición no es válida: línea de petición o cabecera
	 *         incorrecta, {@code Content-Length} no numérico, cuerpo demasiado grande o incompleto
	 */
	public static HttpRequest read(BufferedReader in) throws IOException {
		String line = in.readLine();
		if (line == null) {
			return null;
		}
		
		String[] parts = line.split(" ");
		if (parts.length != 3 || !parts[2].startsWith("HTTP/")) {
			throw new IllegalArgumentException("Invalid request line");
		}
		
		HttpRequest r = new HttpRequest();
		r.method = parts[0];
		r.target = parts[1];
		r.version = parts[2];
		
		while ((line = in.readLine()) != null && !line.isEmpty()) {
			int i = line.indexOf(':');
			if (i <= 0) {
				throw new IllegalArgumentException("Invalid header");
			}
			
			r.headers.put(line.substring(0, i).trim().toLowerCase(), line.substring(i + 1).trim());
		}
		
		String cl = r.headers.get("content-length");
		if (cl != null) {
			int n;
			try {
				n = Integer.parseInt(cl);
				
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException("Invalid Content-Length");
			}
			
			if (n < 0 || n > MAX_BODY) {
				throw new IllegalArgumentException("Body too large");
			}
			
			char[] buf = new char[n];
			int total = 0;
			while (total < n) {
				int read = in.read(buf, total, n - total);
				if (read == -1) {
					throw new IllegalArgumentException("Incomplete body");
				}
				
				total += read;
			}
			
			r.body = new String(buf);
		}
		
		return r;
	}
	
	/**
	 * Devuelve la ruta del recurso, sin la cadena de consulta.
	 *
	 * @return el destino hasta el carácter "?" (o completo si no lo hay)
	 */
	public String getPath() {
		int i = target.indexOf('?');
		return i < 0 ? target : target.substring(0, i);
	}
	
	/**
	 * Devuelve un parámetro de la petición. Se buscan en la cadena de consulta y,
	 * si el método es POST, también en el cuerpo (application/x-www-form-urlencoded).
	 *
	 * @param name nombre del parámetro
	 * @return su valor decodificado, o {@code null} si no existe
	 */
	public String getParameter(String name) {
		return getParameters().get(name);
	}
	
	/**
	 * Devuelve todos los parámetros de la petición, en el orden en que aparecen.
	 *
	 * @return vista de solo lectura de los parámetros decodificados
	 */
	public Map<String, String> getParameters() {
		if (parameters == null) {
			parameters = new LinkedHashMap<>();
			int i = target.indexOf('?');
			if (i >= 0) {
				parse(target.substring(i + 1));
			}
			
			if ("POST".equals(method)) {
				parse(body);
			}
		}
		
		return Collections.unmodifiableMap(parameters);
	}
	
	/**
	 * Analiza una cadena "clave=valor&amp;clave=valor" y añade los parámetros
	 * decodificados. Un parámetro sin "=" se guarda con valor vacío.
	 *
	 * @param s cadena con los parámetros codificados
	 */
	private void parse(String s) {
		for (String pair : s.split("&")) {
			if (pair.isEmpty()) {
				continue;
			}
			
			int j = pair.indexOf('=');
			String k = j < 0 ? pair : pair.substring(0, j);
			String v = j < 0 ? "" : pair.substring(j + 1);
			parameters.put(decode(k), decode(v));
		}
	}
	
	/**
	 * Decodifica un texto codificado en formato URL.
	 *
	 * @param s texto codificado
	 * @return texto decodificado
	 * @throws IllegalArgumentException si la codificación no es válida
	 */
	private static String decode(String s) {
		try {
			return URLDecoder.decode(s, "UTF-8");
			
		} catch (UnsupportedEncodingException e) {
			throw new IllegalStateException("UTF-8 not supported", e);
		}
	}

	/**
	 * Devuelve el valor de una cabecera.
	 *
	 * @param name nombre de la cabecera, sin distinguir mayúsculas
	 * @return su valor, o {@code null} si no existe
	 */
	public String getHeader(String name) {
		return headers.get(name.toLowerCase());
	}
	
	public String getMethod() {
		return method;
	}

	public String getTarget() {
		return target;
	}

	public String getVersion() {
		return version;
	}

	public Map<String, String> getHeaders() {
		return Collections.unmodifiableMap(headers);
	}

	public String getBody() {
		return body;
	}
}
