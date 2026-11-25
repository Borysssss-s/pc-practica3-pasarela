package pc.common.model.enums;

/**
 * Tipos de mensaje de control que un cliente puede enviar a un servidor.
 * <p>
 * Cada control afecta únicamente al servidor que lo recibe.
 */
public enum ControlType {
	
	/** Cambia la codificación de los mensajes del servidor entre XML y JSON. Parámetro: {@code encoding}. */
	CHANGE_ENCODING,
	
	/** Cambia la frecuencia de envío de tramas, entre 1 y 10 Hz. Parámetro: {@code freq}. */
	CHANGE_FREQ,
	
	/** Activa o desactiva el envío de tramas. No tiene parámetros. */
	TOGGLE_ACTIVE,
	
	/** Cambia la unidad de una variable y convierte su valor. Parámetros: {@code variable} y {@code unit}. */
	CHANGE_UNITS
}