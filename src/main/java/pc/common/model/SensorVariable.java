package pc.common.model;

/**
 * Lectura de una variable de un sensor: nombre, valor y unidad.
 * <p>
 * Es un dato puro que viaja dentro de las tramas de distribución. La generación
 * de los valores y la conversión de unidades se hacen en el servidor, en
 * {@code SensorSource}, para que el rango y la lógica de conversión no formen
 * parte del mensaje serializado.
 */
public class SensorVariable {

	/** Nombre de la variable, por ejemplo {@code temperatura}. */
	private String name;
	
	/** Valor medido, expresado en {@link #unit}. */
	private double value;
	
	/** Símbolo de la unidad, por ejemplo {@code degC}. */
	private String unit;

	/**
	 * Crea una lectura de variable.
	 *
	 * @param name  nombre de la variable
	 * @param value valor medido
	 * @param unit  símbolo de la unidad
	 */
	public SensorVariable(String name, double value, String unit) {
		this.name = name;
		this.value = value;
		this.unit = unit;
	}

	public void setName(String name) {
		this.name = name;
	}

	public void setValue(double value) {
		this.value = value;
	}

	public void setUnit(String unit) {
		this.unit = unit;
	}

	public String getName() {
		return name;
	}

	public double getValue() {
		return value;
	}

	public String getUnit() {
		return unit;
	}

	/**
	 * Devuelve la variable con el formato {@code nombre:valor unidad}.
	 *
	 * @return descripción legible de la lectura
	 */
	@Override
	public String toString() {
		return name + ":" + value + " " + unit;
	}
}