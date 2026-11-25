package pc.common.serialization.json;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonParseException;
import java.lang.reflect.Type;

import pc.common.model.ControlMessage;
import pc.common.model.ControlResponse;
import pc.common.model.DistributionMessage;
import pc.common.model.Message;
import pc.common.serialization.MessageSerializer;

/**
 * Serializador de mensajes en formato JSON, implementado con GSON.
 * <p>
 * GSON convierte automáticamente todos los atributos de los mensajes, incluidos
 * los heredados de {@link Message}, en pares clave–valor, y los reconstruye a
 * partir de la clase concreta indicada al deserializar.
 */
public class JSONSerializer implements MessageSerializer {
	
	/** Instancia de GSON configurada para los mensajes del protocolo. */
	private final Gson gson;
	
	/**
	 * Crea el serializador, registrando el deserializador de la clase abstracta
	 * {@link Message} y activando la salida con sangría para que los ficheros de
	 * traza sean legibles.
	 */
	public JSONSerializer() {
		this.gson = new GsonBuilder()
						.registerTypeAdapter(Message.class, new MessageDeserializer())
						.setPrettyPrinting()
						.create();
								
	}
	
	/**
	 * Convierte un mensaje en JSON.
	 *
	 * @param message mensaje a serializar
	 * @return representación JSON del mensaje
	 */
	@Override
	public String serialize(Message message) {
		return gson.toJson(message);
	}
	
	/**
	 * Reconstruye un mensaje a partir de su representación JSON.
	 *
	 * @param data texto JSON recibido
	 * @param type clase concreta del mensaje esperado
	 * @return mensaje reconstruido
	 * @throws com.google.gson.JsonSyntaxException si el texto no es un JSON válido para esa clase
	 */
	@Override
	public Message deserialize(String data, Class<? extends Message> type) {
		return gson.fromJson(data, type);
	}
	
	/**
	 * Deserializador para la clase abstracta {@link Message}.
	 * <p>
	 * GSON no puede instanciar una clase abstracta, así que, cuando se pide un
	 * {@code Message} genérico, este adaptador lee el campo {@code type} del JSON
	 * y lo reconstruye como la subclase correspondiente.
	 */
	private static class MessageDeserializer implements JsonDeserializer<Message> {
		
		/** Instancia de GSON sin adaptadores, para no volver a invocar este deserializador. */
		private final Gson gson = new Gson();
		
		/**
		 * Reconstruye un mensaje como la subclase indicada por su campo {@code type}.
		 *
		 * @param json    elemento JSON del mensaje
		 * @param typeOfT tipo solicitado ({@code Message})
		 * @param context contexto de deserialización de GSON
		 * @return mensaje de la subclase correspondiente
		 * @throws JsonParseException si el tipo de mensaje no es conocido
		 */
		@Override
		public Message deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
			
			String messageType = json.getAsJsonObject().get("type").getAsString();
			
			switch (messageType) {
				case "DIST": return gson.fromJson(json, DistributionMessage.class);
				case "CTRL": return gson.fromJson(json, ControlMessage.class);
				case "RESP": return gson.fromJson(json, ControlResponse.class);
				default: throw new JsonParseException("Message type unknown: " + messageType);
			}
		}
	}
}