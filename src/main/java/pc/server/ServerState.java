package pc.server;

import pc.common.model.enums.EncodingType;

/**
 * Estado configurable de un servidor: codificación, frecuencia de envío y
 * activación, además de sus datos fijos de identificación.
 * <p>
 * Lo comparten los dos hilos del servidor: el receptor de controles lo
 * modifica y el emisor de tramas lo lee en cada periodo. Por eso los métodos
 * que acceden a los valores modificables son {@code synchronized}.
 * <p>
 * Las validaciones se hacen aquí y no en quien llama, de modo que el servidor
 * no puede quedar en un estado inválido venga el cambio de donde venga.
 */
public class ServerState {

	/** Frecuencia mínima de envío de tramas, en Hz. */
	private static final int MIN_FREQ_HZ = 1;
	
	/** Frecuencia máxima de envío de tramas, en Hz. */
	public static final int MAX_FREQ_HZ = 10;

	/** Codificación de los mensajes que envía el servidor. */
	private EncodingType encoding;
	
	/** Frecuencia de envío de tramas, en Hz. */
	private int freqHz;
	
	/** Indica si el servidor envía tramas. */
	private boolean active;
	
	/** Dirección IP del servidor. */
	private final String serverIp;
	
	/** Identificador del servidor. */
	private final int serverId;
	
	/** Puerto en el que el servidor recibe los mensajes de control. */
	private final int controlPort;

	/**
	 * Crea el estado inicial del servidor: codificación XML, 1 Hz y activo.
	 *
	 * @param serverId    identificador del servidor
	 * @param controlPort puerto de control
	 * @param serverIp    dirección IP del servidor
	 */
	public ServerState(int serverId, int controlPort, String serverIp) {
		this.serverId = serverId;
		this.controlPort = controlPort;
		this.serverIp = serverIp;
		this.encoding = EncodingType.XML;
		this.freqHz = 1;
		this.active = true;
	}

	public synchronized EncodingType getEncoding() {
		return encoding;
	}

	public synchronized int getFreqHz() {
		return freqHz;
	}

	public synchronized boolean isActive() {
		return active;
	}

	public String getServerIp() {
		return serverIp;
	}

	public int getServerId() {
		return serverId;
	}

	public int getControlPort() {
		return controlPort;
	}

	public synchronized void setEncoding(EncodingType encoding) {
		this.encoding = encoding;
	}

	/**
	 * Cambia la frecuencia de envío de tramas.
	 *
	 * @param freqHz nueva frecuencia, en Hz
	 * @throws IllegalArgumentException si está fuera del rango permitido, entre
	 *         {@link #MIN_FREQ_HZ} y {@link #MAX_FREQ_HZ}
	 */
	public synchronized void setFreqHz(int freqHz) {
		if (freqHz < MIN_FREQ_HZ || freqHz > MAX_FREQ_HZ) {
			throw new IllegalArgumentException("Frequency must be between " + MIN_FREQ_HZ + " and " + MAX_FREQ_HZ + " Hz.");
		}
		this.freqHz = freqHz;
	}

	public synchronized void setActive(boolean active) {
		this.active = active;
	}

	/**
	 * Devuelve un resumen del estado del servidor.
	 *
	 * @return identificador, codificación, frecuencia y activación
	 */
	@Override
	public String toString() {
		return "Server " + serverId + " [" + encoding + "] " + freqHz + "Hz active=" + active;
	}

	/**
	 * Invierte el estado de activación del servidor de forma atómica.
	 *
	 * @return {@code true} si el servidor queda activo
	 */
	public synchronized boolean toggleActive() {
	    active = !active;
	    return active;
	}
}