package pc.server;

/**
 * Unidades en las que pueden expresarse las variables de los sensores, con su
 * conversión entre ellas.
 * <p>
 * Cada unidad pertenece a una magnitud ({@link Dimension}) y solo puede
 * convertirse a otra de la misma magnitud. Cada magnitud tiene una unidad base,
 * la que tiene factor 1 y desplazamiento 0: {@code degC}, {@code hPa},
 * {@code ug/m3}, {@code km/h} y {@code %}.
 * <p>
 * Todas las conversiones son lineales: el valor en la unidad base es
 * {@code valor * factor + offset}. El desplazamiento solo es distinto de cero
 * en las temperaturas. Para convertir entre dos unidades cualesquiera se pasa
 * por la unidad base.
 */
public enum Unit {

	/** Grados Celsius (unidad base de temperatura). */
	DEG_C("degC", Dimension.TEMPERATURE, 1.0, 0.0),
	/** Grados Fahrenheit. */
	DEG_F("degF", Dimension.TEMPERATURE, 5.0 / 9.0, -32.0 * 5.0 / 9.0),
	/** Kelvin. */
	KELVIN("K", Dimension.TEMPERATURE, 1.0, -273.15),

	/** Hectopascales (unidad base de presión). */
	HPA("hPa", Dimension.PRESSURE, 1.0, 0.0),
	/** Kilopascales. */
	KPA("kPa", Dimension.PRESSURE, 10.0, 0.0),
	/** Milímetros de mercurio. */
	MMHG("mmHg", Dimension.PRESSURE, 1.33322, 0.0),

	/** Microgramos por metro cúbico (unidad base de concentración). */
	UG_M3("ug/m3", Dimension.CONCENTRATION, 1.0, 0.0),
	/** Miligramos por metro cúbico. */
	MG_M3("mg/m3", Dimension.CONCENTRATION, 1000.0, 0.0),

	/** Kilómetros por hora (unidad base de velocidad). */
	KM_H("km/h", Dimension.SPEED, 1.0, 0.0),
	/** Metros por segundo. */
	M_S("m/s", Dimension.SPEED, 3.6, 0.0),
	/** Nudos. */
	KNOT("kn", Dimension.SPEED, 1.852, 0.0),

	/** Porcentaje (sin unidades alternativas). */
	PERCENT("%", Dimension.RATIO, 1.0, 0.0);

	/**
	 * Magnitudes físicas. Solo se puede convertir entre unidades de la misma magnitud.
	 */
	public enum Dimension {
		/** Temperatura. */
		TEMPERATURE,
		/** Presión. */
		PRESSURE,
		/** Concentración de un contaminante en el aire. */
		CONCENTRATION,
		/** Velocidad. */
		SPEED,
		/** Proporción, como la humedad relativa. */
		RATIO
	}

	/** Símbolo de la unidad, tal como aparece en los mensajes. */
	private final String symbol;
	
	/** Magnitud a la que pertenece la unidad. */
	private final Dimension dimension;
	
	/** Factor de multiplicación para pasar a la unidad base. */
	private final double factor;
	
	/** Desplazamiento que se suma para pasar a la unidad base. */
	private final double offset;

	Unit(String symbol, Dimension dimension, double factor, double offset) {
		this.symbol = symbol;
		this.dimension = dimension;
		this.factor = factor;
		this.offset = offset;
	}

	public String getSymbol() {
		return symbol;
	}

	public Dimension getDimension() {
		return dimension;
	}

	/**
	 * Convierte un valor de esta unidad a la unidad base de su magnitud.
	 *
	 * @param value valor en esta unidad
	 * @return valor en la unidad base
	 */
	public double toBase(double value) {
		return value * this.factor + this.offset;
	}

	/**
	 * Convierte un valor de la unidad base de su magnitud a esta unidad.
	 *
	 * @param baseValue valor en la unidad base
	 * @return valor en esta unidad
	 */
	public double fromBase(double baseValue) {
		return (baseValue - this.offset) / this.factor;
	}

	/**
	 * Convierte un valor de esta unidad a otra de la misma magnitud.
	 *
	 * @param value  valor en esta unidad
	 * @param target unidad de destino
	 * @return valor en la unidad de destino
	 * @throws IllegalArgumentException si la unidad de destino es de otra magnitud
	 */
	public double convertTo(double value, Unit target) {
		if (target.dimension != this.dimension) {
			throw new IllegalArgumentException("Cannot convert " + symbol + " to " + target.symbol);
		}

		return target.fromBase(toBase(value));
	}

	/**
	 * Obtiene la unidad correspondiente a un símbolo, sin distinguir mayúsculas.
	 *
	 * @param symbol símbolo de la unidad, por ejemplo {@code degF}
	 * @return unidad correspondiente
	 * @throws IllegalArgumentException si el símbolo no corresponde a ninguna unidad
	 */
	public static Unit fromSymbol(String symbol) {
		for (Unit unit : values()) {
			if (unit.symbol.equalsIgnoreCase(symbol)) {
				return unit;
			}
		}

		throw new IllegalArgumentException("Unknown unit: " + symbol);
	}
}