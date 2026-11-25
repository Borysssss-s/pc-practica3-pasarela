package pc.gateway;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

import pc.common.model.DistributionMessage;

/**
 *  Almacén de los últimos valores recibidos de cada estación.
 *  Lo escribe el hilo de recepción broadcast y lo leen los hilos de 
 *  HTTP, REST, correo y MQTT, por lo que es seguro entre hilos.
 */
public class LatestValuesStore {
	
	private static final Logger LOGGER = Logger.getLogger(LatestValuesStore.class.getName());
	
	/** Último mensaje de cada estación, indexado por id de servidor. */
	private final Map<Integer, DistributionMessage> latest = new ConcurrentHashMap<>();
	
	/** Componentes a los que se avisa cuando llega un dato nuevo. */
	private final List<DataListener> listeners = new CopyOnWriteArrayList<>();
	
	/**
	 *  Guarda el mensaje como último valor de su estación y avisa a los oyentes.
	 *  Un fallo en un oyente no afecta a la recepción ni a los demás oyentes.
	 *  
	 *  @param message mensaje de distribución recibido
	 */
	public void update(DistributionMessage message) {
		latest.put(message.getServerId(), message);
		for (DataListener listener : listeners) {
			try {
				listener.onData(message);
			
			} catch (RuntimeException e) {
				LOGGER.log(Level.WARNING, "Error notifying listener", e);
			}
		}
	}
	
	/**
	 *  Devuelve el último mensaje de una estación.
	 *  
	 *  @param serverId id de la estación
	 *  @return último mensaje, o {@code null} si aún no se ha recibido ninguno
	 */
	public DistributionMessage get(int serverId) {
		return latest.get(serverId);
	}
	
	/**
	 *  Devuelve una copia ordenada por id de los últimos mensajes de todas las estaciones.
	 *  
	 *  @return mapa no modificable id -> último mensaje
	 */
	public Map<Integer, DistributionMessage> getAll() {
		return Collections.unmodifiableMap(new TreeMap<>(latest));
	}
	
	/**
	 *  Registra un oyente que será avisado con cada dato nuevo.
	 *  
	 *  @param listener oyente a registrar
	 */
	public void addListener(DataListener listener) {
		listeners.add(listener);
	}
	
	/**
	 *  Elimina un oyente registrado.
	 *  
	 *  @param listener oyente a eliminar
	 */
	public void removeListener(DataListener listener) {
		listeners.remove(listener);
	}
}
