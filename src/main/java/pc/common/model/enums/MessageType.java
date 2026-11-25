package pc.common.model.enums;

/**
 * Tipos de mensaje del protocolo, indicados en el campo {@code TYPE} de la cabecera.
 */
public enum MessageType {
	
	/** Trama de distribución, enviada por broadcast del servidor a los clientes. */
	DIST,
	
	/** Mensaje de control, enviado por unicast de un cliente a un servidor. */
	CTRL,
	
	/** Respuesta a un mensaje de control, enviada por el servidor al cliente que lo envió. */
	RESP
}