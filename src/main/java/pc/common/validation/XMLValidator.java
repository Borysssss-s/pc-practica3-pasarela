package pc.common.validation;

import java.io.IOException;
import java.io.StringReader;
import java.util.logging.Logger;

import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;

import org.xml.sax.SAXException;

/**
 * Valida los mensajes XML recibidos contra los esquemas XSD del protocolo.
 * <p>
 * Hay un esquema por cada tipo de mensaje: tramas de distribución, mensajes de
 * control y respuestas. Los esquemas se cargan una sola vez, al crear el
 * validador, desde los recursos del proyecto ({@code src/main/resources/schemas}).
 * <p>
 * Un {@link Validator} no es seguro entre hilos, así que cada hilo receptor
 * usa su propia instancia de esta clase.
 */
public class XMLValidator {
	
	/** Ruta del esquema de las tramas de distribución. */
	private static final String XSD_DISTRIBUTION = "/schemas/distribution.xsd";
	
	/** Ruta del esquema de los mensajes de control. */
	private static final String XSD_CONTROL = "/schemas/control.xsd";
	
	/** Ruta del esquema de las respuestas de control. */
	private static final String XSD_RESPONSE = "/schemas/response.xsd";
	
	private static final Logger logger = Logger.getLogger(XMLValidator.class.getName());
	
	/** Validador de las tramas de distribución. */
	private final Validator distributionValidator;
	
	/** Validador de los mensajes de control. */
	private final Validator controlValidator;
	
	/** Validador de las respuestas de control. */
	private final Validator responseValidator;
	
	/**
	 * Crea el validador cargando los tres esquemas XSD.
	 *
	 * @throws SAXException si algún esquema no se encuentra o no es válido
	 */
	public XMLValidator() throws SAXException {
		SchemaFactory factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
		
		this.distributionValidator = loadValidator(factory, XSD_DISTRIBUTION);
		this.controlValidator = loadValidator(factory, XSD_CONTROL);
		this.responseValidator = loadValidator(factory, XSD_RESPONSE);
	}
	
	/**
	 * Valida una trama de distribución contra {@code distribution.xsd}.
	 *
	 * @param xml mensaje XML recibido
	 * @return {@code true} si el mensaje es válido
	 */
	public boolean validateDistribution(String xml) {
		return validate(distributionValidator, xml);
	}
	
	/**
	 * Valida un mensaje de control contra {@code control.xsd}.
	 *
	 * @param xml mensaje XML recibido
	 * @return {@code true} si el mensaje es válido
	 */
	public boolean validateControl(String xml) {
		return validate(controlValidator, xml);
	}
	
	/**
	 * Valida una respuesta de control contra {@code response.xsd}.
	 *
	 * @param xml mensaje XML recibido
	 * @return {@code true} si el mensaje es válido
	 */
	public boolean validateResponse(String xml) {
		return validate(responseValidator, xml);
	}
	
	/**
	 * Valida un mensaje con el validador indicado, registrando el motivo si falla.
	 *
	 * @param validator validador del esquema correspondiente
	 * @param xml       mensaje XML
	 * @return {@code true} si el mensaje es válido
	 */
	private boolean validate(Validator validator, String xml) {
		try {
			validator.validate(new StreamSource(new StringReader(xml)));
			return true;
		} catch (SAXException | IOException e) {
			logger.warning("XML validation failed: " + e.getMessage());
			return false;
		}
	}
	
	/**
	 * Carga un esquema XSD de los recursos del proyecto y crea su validador.
	 *
	 * @param factory fábrica de esquemas XML Schema
	 * @param path    ruta del esquema dentro de los recursos
	 * @return validador del esquema
	 * @throws SAXException si el esquema no se encuentra o no es válido
	 */
	private Validator loadValidator(SchemaFactory factory, String path) throws SAXException {
		Schema schema = factory.newSchema(new StreamSource(getClass().getResourceAsStream(path)));
		return schema.newValidator();
	}
}