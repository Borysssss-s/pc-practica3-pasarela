package pc.common.serialization.xml;

import java.io.StringReader;
import java.util.Map;

import javax.xml.parsers.SAXParserFactory;

import org.xml.sax.InputSource;

import pc.common.model.ControlMessage;
import pc.common.model.ControlResponse;
import pc.common.model.DistributionMessage;
import pc.common.model.Message;
import pc.common.model.SensorVariable;
import pc.common.model.enums.ControlType;
import pc.common.model.enums.EncodingType;

/**
 * Analizador de mensajes XML basado en SAX.
 * <p>
 * Recorre el documento de forma secuencial sin cargarlo entero en memoria. Un
 * {@link SAXMessageHandler} recoge los elementos durante el recorrido y, al
 * terminar, esta clase construye el mensaje a partir de ellos.
 * <p>
 * Se crea un manejador nuevo en cada llamada y la clase no guarda estado, por
 * lo que una misma instancia puede usarse desde varios hilos.
 */
public class SAXXMLParser implements XMLParser {
	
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
		SAXMessageHandler handler = new SAXMessageHandler();
		SAXParserFactory.newInstance().newSAXParser().parse(new InputSource(new StringReader(xml)), handler);
		
		if (type == DistributionMessage.class) {
			return buildDistribution(handler);
			
		} else if (type == ControlMessage.class) {
			return buildControl(handler);
			
		} else if (type == ControlResponse.class) {
			return buildResponse(handler);
		}
		
		throw new IllegalArgumentException("Message type unknown: " + type);
	}
	
	/**
	 * Construye una trama de distribución a partir de los elementos recogidos,
	 * con una variable por cada elemento {@code variable}.
	 *
	 * @param h manejador con los elementos del mensaje
	 * @return trama de distribución
	 */
	private DistributionMessage buildDistribution(SAXMessageHandler h) {
		int serverId = Integer.parseInt(h.getField("serverId"));
		String serverIp = h.getField("serverIp");
		int controlPort = Integer.parseInt(h.getField("controlPort"));
		long timestamp = Long.parseLong(h.getField("timestamp"));
		
		DistributionMessage msg = new DistributionMessage(serverId, EncodingType.XML, serverIp, controlPort);
		msg.setTimestamp(timestamp);
		
		for (Map<String, String> v : h.getItems()) {
			msg.addVariable(new SensorVariable(v.get("name"), Double.parseDouble(v.get("value")), v.get("unit")));
		}
		
		return msg;
	}
	
	/**
	 * Construye un mensaje de control a partir de los elementos recogidos,
	 * conservando su {@code requestId} original.
	 *
	 * @param h manejador con los elementos del mensaje
	 * @return mensaje de control
	 */
	private ControlMessage buildControl(SAXMessageHandler h) {
		int serverId = Integer.parseInt(h.getField("serverId"));
		String clientIp = h.getField("clientIp");
		int clientPort = Integer.parseInt(h.getField("clientPort"));
		long timestamp = Long.parseLong(h.getField("timestamp"));
		ControlType controlType = ControlType.valueOf(h.getField("controlType"));
		
		ControlMessage msg = new ControlMessage(serverId, EncodingType.XML, controlType, clientIp, clientPort);
		msg.setTimestamp(timestamp);
		msg.setRequestId(h.getField("requestId"));
		
		for (Map<String, String> p : h.getItems()) {
			msg.addParameter(p.get("key"), p.get("value"));
		}
		
		return msg;
	}
	
	/**
	 * Construye una respuesta de control a partir de los elementos recogidos.
	 *
	 * @param h manejador con los elementos del mensaje
	 * @return respuesta de control
	 */
	private ControlResponse buildResponse(SAXMessageHandler h) {
		int serverId = Integer.parseInt(h.getField("serverId"));
		long timestamp = Long.parseLong(h.getField("timestamp"));
		boolean success = Boolean.parseBoolean(h.getField("success"));
		String description = h.getField("description");
		
		ControlResponse msg = new ControlResponse(serverId, EncodingType.XML, success, description);
		msg.setTimestamp(timestamp);
		
		return msg;
	}
}