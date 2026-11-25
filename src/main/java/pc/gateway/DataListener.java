package pc.gateway;

import pc.common.model.DistributionMessage;

/**
 *  Interfaz para los componentes que necesitan enterarse de cada dato nuevo
 *  que llega a la pasarela, por ejemplo para publicarlo por MQTT.
 */
public interface DataListener {
	
	/**
	 *  Se invoca cada vez que se recibe un mensaje de distribución.
	 *  
	 *  @param message último mensaje recibido de una estación
	 */
	void onData(DistributionMessage message);
}
