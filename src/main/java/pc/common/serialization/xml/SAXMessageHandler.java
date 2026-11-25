package pc.common.serialization.xml;

import java.util.Collections;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Manejador SAX que recoge el contenido de un mensaje XML del protocolo.
 * <p>
 * SAX no construye ningún árbol: recorre el documento y avisa de cada etiqueta
 * de apertura, de cada fragmento de texto y de cada etiqueta de cierre. Este
 * manejador guarda lo que le interesa de esos avisos en dos estructuras:
 * <ul>
 *   <li>{@code fields}: los elementos simples, como {@code serverId} o {@code timestamp}.</li>
 *   <li>{@code items}: los elementos repetidos ({@code variable} y {@code parameter}),
 *       cada uno como un mapa con sus subelementos.</li>
 * </ul>
 * A partir de ellos, {@link SAXXMLParser} construye el mensaje.
 * <p>
 * Guarda el estado del documento que está leyendo, así que debe crearse uno
 * nuevo para cada mensaje.
 */
public class SAXMessageHandler extends DefaultHandler {
	
	/** Elementos simples del mensaje, por nombre. */
	private final Map<String, String> fields = new HashMap<>();
	
	/** Elementos repetidos del mensaje, cada uno con sus subelementos. */
	private final List<Map<String, String>> items = new ArrayList<>();
	
	/** Texto acumulado del elemento que se está leyendo. */
	private final StringBuilder text = new StringBuilder();
	
	/** Elemento repetido en curso, o {@code null} si no se está dentro de ninguno. */
	private Map<String, String> currentItem;
	
	/**
	 * Se invoca al abrirse cada elemento. Vacía el texto acumulado y, si el
	 * elemento es repetido, empieza a recoger sus subelementos.
	 */
	@Override
	public void startElement(String uri, String localName, String qName, Attributes attributes) {
		text.setLength(0);
		
		if (isItem(qName)) {
			currentItem = new HashMap<>();
		}
	}
	
	/**
	 * Se invoca con el texto que hay entre etiquetas.
	 * <p>
	 * El parser puede entregar el texto de un mismo elemento en varias llamadas,
	 * por lo que se acumula y solo se usa al cerrarse el elemento.
	 */
	@Override
	public void characters(char[] ch, int start, int length) {
		text.append(ch, start, length);
	}
	
	/**
	 * Se invoca al cerrarse cada elemento. Si es un elemento repetido, lo añade a
	 * la lista; si no, guarda su texto en el elemento repetido en curso o, fuera
	 * de él, entre los elementos simples.
	 */
	@Override
	public void endElement(String uri, String localName, String qName) {
		if (isItem(qName)) {
			items.add(currentItem);
			currentItem = null;
			
		} else if (currentItem != null) {
			currentItem.put(qName, text.toString().trim());
			
		} else {
			fields.put(qName, text.toString().trim());
		}
		
		text.setLength(0);
	}
		
	/**
	 * Devuelve el valor de un elemento simple del mensaje.
	 *
	 * @param name nombre del elemento
	 * @return texto del elemento
	 * @throws IllegalArgumentException si el elemento no aparece en el mensaje
	 */
	public String getField(String name) {
		String value = fields.get(name);
		if (value == null) {
			throw new IllegalArgumentException("Missing element: " + name);
		}
		
		return value;
	}
	
	/**
	 * Devuelve los elementos repetidos del mensaje, en el orden en que aparecen.
	 *
	 * @return vista no modificable de los elementos repetidos
	 */
	public List<Map<String, String>> getItems() {
		return Collections.unmodifiableList(items);
	}
	
	/**
	 * Indica si un elemento es de los que pueden repetirse en un mensaje.
	 *
	 * @param qName nombre del elemento
	 * @return {@code true} si es {@code variable} o {@code parameter}
	 */
	private boolean isItem(String qName) {
		return qName.equals("variable") || qName.equals("parameter");
	}
}