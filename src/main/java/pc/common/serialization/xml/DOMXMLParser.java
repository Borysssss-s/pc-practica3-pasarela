package pc.common.serialization.xml;

import java.io.StringReader;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.xml.sax.InputSource;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import pc.common.model.ControlMessage;
import pc.common.model.ControlResponse;
import pc.common.model.DistributionMessage;
import pc.common.model.Message;
import pc.common.model.SensorVariable;
import pc.common.model.enums.ControlType;
import pc.common.model.enums.EncodingType;

/**
 * Analizador de mensajes XML basado en DOM.
 * <p>
 * Carga el documento completo en memoria como un árbol y lo recorre buscando
 * los elementos por su nombre. Es más cómodo de programar que SAX, a cambio de
 * un mayor uso de memoria, irrelevante para mensajes del tamaño de los de este
 * protocolo.
 * <p>
 * No guarda estado entre llamadas, por lo que una misma instancia puede usarse
 * desde varios hilos.
 */
public class DOMXMLParser implements XMLParser {
	
	/**
	 * Analiza un mensaje XML y lo reconstruye como la clase indicada.
	 *
	 * @param xml  mensaje XML recibido
	 * @param type clase concreta del mensaje esperado
	 * @return mensaje reconstruido
	 * @throws Exception si el XML no está bien formado o le faltan elementos
	 * @throws IllegalArgumentException si el tipo de mensaje no es conocido
	 */
	@Override
	public Message parse(String xml, Class<? extends Message> type) throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		DocumentBuilder builder = factory.newDocumentBuilder();
		Document doc = builder.parse(new InputSource(new StringReader(xml)));
		doc.getDocumentElement().normalize();
		
		if (type == DistributionMessage.class) {
			return parseDistribution(doc);
			
		} else if  (type == ControlMessage.class) {
			return parseControl(doc);
		
		} else if (type == ControlResponse.class) {
			return parseResponse(doc);
		}
		
		throw new IllegalArgumentException("Message type unknown: " + type);
	}
	
	/**
	 * Reconstruye una trama de distribución, con una variable por cada elemento {@code variable}.
	 *
	 * @param doc documento DOM del mensaje
	 * @return trama de distribución
	 */
	private DistributionMessage parseDistribution(Document doc) {
		int serverId = Integer.parseInt(getText(doc, "serverId"));
		String serverIp = getText(doc, "serverIp");
		int controlPort = Integer.parseInt(getText(doc, "controlPort"));
		long timestamp = Long.parseLong(getText(doc, "timestamp"));
		
		DistributionMessage msg = new DistributionMessage(serverId, EncodingType.XML, serverIp, controlPort);
		msg.setTimestamp(timestamp);
		
		NodeList variables = doc.getElementsByTagName("variable");
		for (int i = 0; i < variables.getLength(); i++) {
			Element v = (Element) variables.item(i);
			String name = v.getElementsByTagName("name").item(0).getTextContent();
			double value = Double.parseDouble(v.getElementsByTagName("value").item(0).getTextContent());
			String unit = v.getElementsByTagName("unit").item(0).getTextContent();
			msg.addVariable(new SensorVariable(name, value, unit));
		}
		
		return msg;
	}
	
	/**
	 * Reconstruye un mensaje de control, conservando su {@code requestId} original
	 * en lugar del que genera el constructor.
	 *
	 * @param doc documento DOM del mensaje
	 * @return mensaje de control
	 */
	private ControlMessage parseControl(Document doc) {
		int serverId = Integer.parseInt(getText(doc, "serverId"));
		String clientIp = getText(doc, "clientIp");
		int clientPort = Integer.parseInt(getText(doc, "clientPort"));
		long timestamp = Long.parseLong(getText(doc, "timestamp"));
		ControlType controlType = ControlType.valueOf(getText(doc, "controlType"));
		
		ControlMessage msg = new ControlMessage(serverId, EncodingType.XML, controlType, clientIp, clientPort);
		msg.setTimestamp(timestamp);
		msg.setRequestId(getText(doc, "requestId"));
		
		NodeList parameters = doc.getElementsByTagName("parameter");
		for (int i = 0; i < parameters.getLength(); i++) {
			Element p = (Element) parameters.item(i);
			String key = p.getElementsByTagName("key").item(0).getTextContent();
			String value = p.getElementsByTagName("value").item(0).getTextContent();
			msg.addParameter(key, value);
		}
		
		return msg;
	}
	
	/**
	 * Reconstruye una respuesta de control.
	 *
	 * @param doc documento DOM del mensaje
	 * @return respuesta de control
	 */
	private ControlResponse parseResponse(Document doc) {
		int serverId = Integer.parseInt(getText(doc, "serverId"));
		long timestamp = Long.parseLong(getText(doc, "timestamp"));
		boolean success = Boolean.parseBoolean(getText(doc, "success"));
		String description = getText(doc, "description");
		
		ControlResponse msg = new ControlResponse(serverId, EncodingType.XML, success, description);
		msg.setTimestamp(timestamp);
		
		return msg;
	}
	
	/**
	 * Devuelve el texto del primer elemento del documento con el nombre indicado.
	 *
	 * @param doc documento DOM
	 * @param tag nombre del elemento
	 * @return contenido de texto del elemento
	 */
	private String getText(Document doc, String tag) {
		return doc.getElementsByTagName(tag).item(0).getTextContent();
	}
}