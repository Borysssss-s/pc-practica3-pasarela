package pc.server;

import java.util.Random;

import pc.common.model.SensorVariable;

/**
 * Sensor simulado de una variable del servidor.
 * <p>
 * Guarda el nombre de la variable, su rango de valores razonables y su unidad.
 * En cada lectura genera un valor aleatorio dentro del rango, expresado en la
 * unidad original, y lo convierte a la unidad actual, que puede cambiarse con
 * un mensaje de control.
 * <p>
 * El rango y la lógica de conversión se mantienen aquí, y no en
 * {@link SensorVariable}, para que no formen parte del mensaje serializado.
 */
public class SensorSource {
	
	/** Generador aleatorio compartido por todos los sensores. */
	private static final Random random = new Random();
	
	/** Nombre de la variable. */
	private final String name;
	
	/** Unidad en la que está expresado el rango. */
	private final Unit originalUnit;
	
	/** Valor mínimo del rango, en la unidad original. */
	private final double min;
	
	/** Valor máximo del rango, en la unidad original. */
	private final double max;
	
	/**
	 * Unidad en la que se envían las lecturas. Es {@code volatile} porque la
	 * cambia el receptor de controles y la lee el emisor de tramas.
	 */
	private volatile Unit currentUnit;
	
	/**
	 * Crea un sensor con su rango de valores.
	 *
	 * @param name nombre de la variable
	 * @param unit unidad en la que se expresan el rango y, inicialmente, las lecturas
	 * @param min  valor mínimo del rango
	 * @param max  valor máximo del rango
	 */
	public SensorSource(String name, Unit unit, double min, double max) {
		this.name = name;
		this.originalUnit = unit;
		this.min = min;
		this.max = max;
		this.currentUnit = unit;
	}
	
	public String getName() {
		return name;
	}

	public Unit getCurrentUnit() {
		return currentUnit;
	}
	
	/**
	 * Cambia la unidad en la que se envían las lecturas.
	 *
	 * @param newUnit nueva unidad
	 * @throws IllegalArgumentException si la unidad es de otra magnitud
	 */
	public void setUnit(Unit newUnit) {
		if (newUnit.getDimension() != originalUnit.getDimension()) {
			throw new IllegalArgumentException("Cannot express " + name + " in " + newUnit.getSymbol());
		}
		this.currentUnit = newUnit;
	}
	
	/**
	 * Genera una lectura nueva de la variable.
	 * <p>
	 * La unidad actual se lee una sola vez, para que el valor y la etiqueta de
	 * la lectura sean siempre coherentes aunque otro hilo la cambie entretanto.
	 *
	 * @return lectura con un valor aleatorio del rango, convertido a la unidad
	 *         actual y redondeado a dos decimales
	 */
	public SensorVariable read() {
		Unit unit = currentUnit;
		
		double value = min + random.nextDouble() * (max - min);
		double converted = originalUnit.convertTo(value, unit);
		double rounded = Math.round(converted * 100.0) / 100.0;
		
		return new SensorVariable(name, rounded, unit.getSymbol());
	}
}