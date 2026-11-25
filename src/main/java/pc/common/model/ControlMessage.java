package pc.common.model;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import pc.common.model.enums.ControlType;
import pc.common.model.enums.EncodingType;
import pc.common.model.enums.MessageType;

/**
 * Mensaje de control que un cliente envía por unicast a un servidor concreto.
 * <p>
 * Contiene el tipo de control, sus parámetros como pares clave–valor y la
 * dirección del cliente. Usar un mapa de parámetros permite que todos los tipos
 * de control compartan la misma clase aunque necesiten datos distintos.
 * <p>
 * Cada mensaje lleva un identificador único ({@code requestId}) que se conserva
 * en los reenvíos, lo que permite al servidor detectar duplicados y no aplicar
 * dos veces el mismo control.
 */
public class ControlMessage extends Message {
	
	/** Tipo de control solicitado. */
	private ControlType controlType;
	
	/** Parámetros del control; su contenido depende de {@link #controlType}. */
	private Map<String, String> parameters;
	
	/** Dirección IP del cliente que envía el control. */
	private String clientIp;
	
	/** Puerto del cliente en el que espera la respuesta. */
	private int clientPort;
	
	/** Identificador único del control, mantenido en todos sus reenvíos. */
	private String requestId;
	
	/**
	 * Crea un mensaje de control sin parámetros y con un identificador único nuevo.
	 *
	 * @param serverId    identificador del servidor de destino
	 * @param encoding    codificación del mensaje
	 * @param controlType tipo de control
	 * @param clientIp    dirección IP del cliente
	 * @param clientPort  puerto del cliente en el que espera la respuesta
	 */
	public ControlMessage(int serverId, EncodingType encoding, ControlType controlType, String clientIp, int clientPort) {
		super(MessageType.CTRL, serverId, encoding);
		
		this.controlType = controlType;
		this.parameters = new HashMap<>();
		this.clientIp = clientIp;
		this.clientPort = clientPort;
		
		this.requestId = UUID.randomUUID().toString();
	}

	public ControlType getControlType() {
		return controlType;
	}

	public void setControlType(ControlType controlType) {
		this.controlType = controlType;
	}

	/**
	 * Devuelve los parámetros del control.
	 *
	 * @return vista no modificable de los parámetros; para añadir uno se usa
	 *         {@link #addParameter(String, String)}
	 */
	public Map<String, String> getParameters() {
		return Collections.unmodifiableMap(parameters);
	}

	public void setParameters(Map<String, String> parameters) {
		this.parameters = parameters;
	}

	public String getClientIp() {
		return clientIp;
	}

	public void setClientIp(String clientIp) {
		this.clientIp = clientIp;
	}

	public int getClientPort() {
		return clientPort;
	}

	public void setClientPort(int clientPort) {
		this.clientPort = clientPort;
	}
	
	/**
	 * Añade un parámetro al control.
	 *
	 * @param key   nombre del parámetro
	 * @param value valor del parámetro
	 */
	public void addParameter(String key, String value) {
		this.parameters.put(key, value);
	}
	
	public String getRequestId() {
		return requestId;
	}

	/**
	 * Establece el identificador del control. Se usa al deserializar un mensaje
	 * recibido, para sustituir el identificador generado por el constructor por
	 * el que venía en el mensaje.
	 *
	 * @param requestId identificador del control
	 */
	public void setRequestId(String requestId) {
		this.requestId = requestId;
	}

	/**
	 * Devuelve una representación legible del control, con los ocho primeros
	 * caracteres del identificador para poder reconocer los reenvíos en los logs.
	 *
	 * @return descripción del control
	 */
	@Override
	public String toString() {
		return "ControlMessage [" + controlType + "] id=" + requestId.substring(0, 8) +  " from " + clientIp + ":" + clientPort + " params=" + parameters;
	}
}