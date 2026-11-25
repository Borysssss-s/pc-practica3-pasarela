package pc.common.model.enums;

/**
 * Formatos de serialización de los mensajes.
 * <p>
 * El formato de cada mensaje se indica en el campo {@code ENC} de la cabecera del
 * protocolo, lo que permite al receptor elegir el deserializador adecuado.
 */
public enum EncodingType {
	
	/** XML, validado con XML Schema en la recepción y analizado con DOM o SAX. */
	XML,
	
	/** JSON, serializado y deserializado con GSON. */
	JSON
}