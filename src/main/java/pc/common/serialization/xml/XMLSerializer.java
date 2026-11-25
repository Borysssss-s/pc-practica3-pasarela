package pc.common.serialization.xml;

import java.io.StringWriter;
import java.util.Map;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import pc.common.model.ControlMessage;
import pc.common.model.ControlResponse;
import pc.common.model.DistributionMessage;
import pc.common.model.Message;
import pc.common.model.SensorVariable;
import pc.common.serialization.MessageSerializer;

/**
 * Serializador de mensajes en formato XML.
 * <p>
 * La serialización (<i>marshalling</i>) construye el documento con DOM y lo
 * convierte en texto con un {@link Transformer}. El orden de los elementos
 * coincide con el definido en los esquemas XSD, porque {@code xs:sequence}
 * exige ese orden para que el mensaje sea válido.
 * <p>
 * La deserialización (<i>unmarshalling</i>) se delega en un {@link DOMXMLParser}
 * o un {@link SAXXMLParser}, según el valor de {@link XMLParserConfig} en el
 * momento de cada llamada.
 */
public class XMLSerializer implements MessageSerializer {
	
	/** Parser DOM, reutilizado en todas las llamadas porque no guarda estado. */
	private final XMLParser domParser = new DOMXMLParser();
	
	/** Parser SAX, reutilizado en todas las llamadas porque no guarda estado. */
	private final XMLParser saxParser = new SAXXMLParser();
	
	/**
	 * Convierte un mensaje en XML.
	 *
	 * @param message mensaje a serializar
	 * @return documento XML con sangría
	 * @throws RuntimeException si se produce un error al construir o transformar el documento
	 */
	@Override
	public String serialize(Message message) {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			DocumentBuilder builder = factory.newDocumentBuilder();
			Document doc = builder.newDocument();
			
			if (message instanceof DistributionMessage) {
				serializeDistribution(doc, (DistributionMessage) message);
				
			} else if (message instanceof ControlMessage) {
				serializeControl(doc, (ControlMessage) message);
				
			} else if (message instanceof ControlResponse) {
				serializeResponse(doc, (ControlResponse) message);
			}
			
			return docToString(doc);
			
		} catch (Exception e) {
			throw new RuntimeException("Error serializing to XML: " + e.getMessage());
		}
	}
	
	/**
	 * Construye el documento de una trama de distribución, según {@code distribution.xsd}.
	 *
	 * @param doc documento vacío en el que se construye el mensaje
	 * @param msg trama de distribución
	 */
	private void serializeDistribution(Document doc, DistributionMessage msg) {
		Element root = doc.createElement("distributionMessage");
		doc.appendChild(root);
		
		addElement(doc, root, "serverId", 	 String.valueOf(msg.getServerId()));
		addElement(doc, root, "serverIp",	 msg.getServerIp());
		addElement(doc, root, "controlPort", String.valueOf(msg.getControlPort()));
		addElement(doc, root, "timestamp",	 String.valueOf(msg.getTimestamp()));
		
		Element variables = doc.createElement("variables");
		root.appendChild(variables);
		
		for (SensorVariable v : msg.getVariables()) {
			Element variable = doc.createElement("variable");
			addElement(doc, variable, "name", 	v.getName());
			addElement(doc, variable, "value", 	String.valueOf(v.getValue()));
			addElement(doc, variable, "unit", 	v.getUnit());
			variables.appendChild(variable);
		}
	}
	
	/**
	 * Construye el documento de un mensaje de control, según {@code control.xsd}.
	 *
	 * @param doc documento vacío en el que se construye el mensaje
	 * @param msg mensaje de control
	 */
	private void serializeControl(Document doc, ControlMessage msg) {
		Element root = doc.createElement("controlMessage");
		doc.appendChild(root);
		
		addElement(doc, root, "serverId", 	 String.valueOf(msg.getServerId()));
		addElement(doc, root, "requestId",   msg.getRequestId());
		addElement(doc, root, "clientIp",	 msg.getClientIp());
		addElement(doc, root, "clientPort",  String.valueOf(msg.getClientPort()));
		addElement(doc, root, "timestamp",	 String.valueOf(msg.getTimestamp()));
		addElement(doc, root, "controlType", msg.getControlType().name());
		
		Element parameters = doc.createElement("parameters");
		root.appendChild(parameters);
		
		for (Map.Entry<String, String> entry : msg.getParameters().entrySet()) {
			Element parameter = doc.createElement("parameter");
			addElement(doc, parameter, "key", 	entry.getKey());
			addElement(doc, parameter, "value", entry.getValue());
			parameters.appendChild(parameter);
		}
	}
	
	/**
	 * Construye el documento de una respuesta de control, según {@code response.xsd}.
	 *
	 * @param doc documento vacío en el que se construye el mensaje
	 * @param msg respuesta de control
	 */
	private void serializeResponse(Document doc, ControlResponse msg) {
		Element root = doc.createElement("controlResponse");
		doc.appendChild(root);
		
		addElement(doc, root, "serverId",    String.valueOf(msg.getServerId()));
		addElement(doc, root, "timestamp",   String.valueOf(msg.getTimestamp()));
		addElement(doc, root, "success",     String.valueOf(msg.isSuccess()));
		addElement(doc, root, "description", msg.getDescription());
	}
	
	/**
	 * Reconstruye un mensaje a partir de su representación XML, usando el parser
	 * configurado en este momento.
	 * <p>
	 * El parser se consulta en cada llamada, por lo que un cambio de configuración
	 * se aplica al siguiente mensaje sin reiniciar el proceso.
	 *
	 * @param data mensaje XML recibido
	 * @param type clase concreta del mensaje esperado
	 * @return mensaje reconstruido
	 * @throws RuntimeException si el XML no se puede analizar
	 */
	@Override
	public Message deserialize(String data, Class<? extends Message> type) {
		XMLParser parser = XMLParserConfig.getType() == XMLParserType.SAX ? saxParser : domParser;
		
		try {
			return parser.parse(data, type);
			
		} catch (Exception e) {
			throw new RuntimeException("Error deserializing XML: " + e.getMessage());
		}
	}
	
	/**
	 * Añade a un elemento un hijo con contenido de texto.
	 *
	 * @param doc    documento al que pertenece el elemento
	 * @param parent elemento padre
	 * @param name   nombre del nuevo elemento
	 * @param value  contenido de texto
	 */
	private void addElement(Document doc, Element parent, String name, String value) {
		Element e = doc.createElement(name);
		e.setTextContent(value);
		parent.appendChild(e);
	}
	
	/**
	 * Convierte un documento DOM en texto XML con sangría.
	 *
	 * @param doc documento a convertir
	 * @return documento en texto
	 * @throws Exception si falla la transformación
	 */
	private String docToString(Document doc) throws Exception {
		Transformer transformer = TransformerFactory.newInstance().newTransformer();
		transformer.setOutputProperty(OutputKeys.INDENT, "yes");
		StringWriter writer = new StringWriter();
		transformer.transform(new DOMSource(doc), new StreamResult(writer));
		return writer.toString();
	}
}