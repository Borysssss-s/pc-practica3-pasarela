package pc.common.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import pc.common.model.enums.EncodingType;
import pc.common.model.enums.MessageType;

/**
 * Trama de distribución que un servidor difunde periódicamente por broadcast.
 * <p>
 * Contiene la lectura actual de cada una de las variables del servidor, con su
 * valor y su unidad, además de la dirección y el puerto de control del servidor
 * que la envía.
 */
public class DistributionMessage extends Message {
	
	/** Variables medidas por el servidor en esta trama. */
	private List<SensorVariable> variables;
	
	/** Dirección IP del servidor que envía la trama. */
	private String serverIp;
	
	/** Puerto en el que el servidor recibe los mensajes de control. */
	private int controlPort;
	
	/**
	 * Crea una trama de distribución sin variables.
	 *
	 * @param serverId    identificador del servidor
	 * @param encoding    codificación de la trama
	 * @param serverIp    dirección IP del servidor
	 * @param controlPort puerto de control del servidor
	 */
	public DistributionMessage(int serverId, EncodingType encoding, String serverIp, int controlPort) {
		super(MessageType.DIST, serverId, encoding);
		this.variables = new ArrayList<>();
		this.serverIp = serverIp;
		this.controlPort = controlPort;
	}

	/**
	 * Devuelve las variables de la trama.
	 *
	 * @return vista no modificable de las variables; para añadir una se usa
	 *         {@link #addVariable(SensorVariable)}
	 */
	public List<SensorVariable> getVariables() {
		return Collections.unmodifiableList(variables);
	}

	public void setVariables(List<SensorVariable> variables) {
		this.variables = variables;
	}

	public String getServerIp() {
		return serverIp;
	}

	public void setServerIp(String serverIp) {
		this.serverIp = serverIp;
	}

	public int getControlPort() {
		return controlPort;
	}

	public void setControlPort(int controlPort) {
		this.controlPort = controlPort;
	}
	
	/**
	 * Añade una variable a la trama.
	 *
	 * @param variable variable con su valor y su unidad
	 */
	public void addVariable(SensorVariable variable) {
		this.variables.add(variable);
	}

	/**
	 * Devuelve el servidor, la codificación y una línea por variable.
	 *
	 * @return descripción legible de la trama
	 */
	@Override
	public String toString() {
		StringBuilder sb = new StringBuilder();
		sb.append("Server ").append(getServerId()).append("[").append(getEncoding()).append("] ");
		
		for (SensorVariable v : variables) {
			sb.append("\n ").append(v.toString());
		}
		
		return sb.toString();
	}
}