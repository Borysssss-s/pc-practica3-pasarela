package pc.common.model;

import pc.common.model.enums.EncodingType;
import pc.common.model.enums.MessageType;

/**
 * Respuesta que un servidor envía al cliente tras procesar un mensaje de control.
 * <p>
 * Indica si el control se aplicó correctamente y describe el resultado o el
 * motivo del fallo. El cliente también genera respuestas fallidas localmente
 * cuando no recibe respuesta del servidor o esta no es válida.
 */
public class ControlResponse extends Message {
	
	/** {@code true} si el control se aplicó correctamente. */
	private boolean success;
	
	/** Descripción del resultado o del motivo del fallo. */
	private String description;
	
	/**
	 * Crea una respuesta de control.
	 *
	 * @param serverId    identificador del servidor que responde
	 * @param encoding    codificación de la respuesta
	 * @param success     {@code true} si el control se aplicó correctamente
	 * @param description descripción del resultado
	 */
	public ControlResponse(int serverId, EncodingType encoding, boolean success, String description) {
		super(MessageType.RESP, serverId, encoding);
		
		this.success = success;
		this.description = description;
	}

	public boolean isSuccess() {
		return success;
	}

	public void setSuccess(boolean success) {
		this.success = success;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}
	
	/**
	 * Devuelve el resultado ({@code OK} o {@code FAIL}) seguido de la descripción.
	 *
	 * @return descripción legible de la respuesta
	 */
	@Override
	public String toString() {
		return "ControlResponse [" + (success ? "OK" : "FAIL") + "] " + description;
	}
}