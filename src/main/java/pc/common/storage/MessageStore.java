package pc.common.storage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.logging.Logger;

import pc.common.model.enums.EncodingType;

/**
 * Guarda en ficheros de traza los mensajes recibidos, tal como llegaron.
 * <p>
 * Cada mensaje se escribe en un fichero propio dentro de la carpeta
 * {@code logs/}, relativa al directorio de ejecución, con la extensión
 * {@code .xml} o {@code .json} según su codificación. Los ficheros se escriben
 * siempre en UTF-8, independientemente de la codificación por defecto del
 * sistema, para que coincidan con la declaración de los documentos XML.
 */
public class MessageStore {
	
	/** Carpeta en la que se guardan las trazas. */
	private static final Path DATA_DIR = Paths.get("logs");
	
	private static final Logger logger = Logger.getLogger(MessageStore.class.getName());
	
	/** Clase de utilidad: no se instancia. */
	private MessageStore() { }
	
	/**
	 * Guarda un mensaje en un fichero de traza nuevo.
	 * <p>
	 * El nombre del fichero es el prefijo indicado, seguido de la marca de tiempo
	 * actual en milisegundos y de la extensión. La carpeta se crea si no existe.
	 * Un error al escribir solo se registra en el log, para no interrumpir el
	 * procesamiento del mensaje.
	 *
	 * @param prefix   prefijo del nombre del fichero, que identifica el receptor y el origen
	 * @param payload  mensaje en XML o JSON
	 * @param encoding codificación del mensaje, que determina la extensión
	 */
	public static void save(String prefix, String payload, EncodingType encoding) {
		String ext = encoding == EncodingType.XML ? ".xml" : ".json";
		Path file = DATA_DIR.resolve(prefix + "_" + System.currentTimeMillis() + ext);
		
		try {
			Files.createDirectories(DATA_DIR);
			Files.write(file, payload.getBytes(StandardCharsets.UTF_8));
			
		} catch (IOException e) {
			logger.warning("Could not save message to " + file + ": " + e.getMessage());
		}
	}
}