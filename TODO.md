# TODO · Práctica 3 · Pasarelas

## 0. Preparación
- [x] Crear proyecto Maven (pc / practica3)
- [x] Estructura de paquetes y clases
- [x] Copiar clases de la P2, schemas y cert/cacert.pem
- [x] pom con Paho y JavaMail
- [x] Repo en GitHub (pc-practica3-pasarela), sin server.pfx
- [x] DataListener
- [x] LatestValuesStore
- [x] Probar que Server y Client de la P2 siguen funcionando

## 1. Conectar el almacén (modificar P2)
- [x] BroadcastReceiver: guardar cada mensaje en LatestValuesStore
- [x] Client: crear el almacén y arrancar/parar los hilos de la pasarela
- [x] GatewayConfig + gateway.properties (puertos, correo, bróker, topics)
- [x] ControlService (validar y enviar controles con ControlSender)

## 2. HTTP / HTTPS (solo lectura)
- [x] HttpRequest y HttpResponse (desde Peticion/Respuesta de la P1)
- [x] ConnectionHandler (un hilo por conexión)
- [x] HttpGateway (puerto 8080)
- [x] HttpsGateway (puerto 8443, TLS)
- [x] Router
- [x] HtmlPages: index.html (enlaces HTTP, REST y datos MQTT)
- [x] HtmlPages: mostrar_datos.html
- [x] Probar desde el navegador (HTTP y HTTPS)

## 3. API REST (lectura y escritura, solo JSON)
- [x] RestHandler: /apirest/muestra_valores
- [x] RestHandler: /apirest/cambia_parametro (freq, encoding, variable, unit)
- [x] Errores también en JSON
- [x] Probar desde el navegador

## 4. MQTT (lectura y escritura)
- [x] Instalar y arrancar Mosquitto en localhost
- [x] MqttTopics (prefijo propio, datos, control, estado)
- [x] MqttGateway: publicar datos como retained
- [x] MqttGateway: atender peticiones de control con QoS 1
- [x] requestId + topic de respuesta, id de cliente único
- [x] Probar con mosquitto_sub / mosquitto_pub
- [x] Mensaje de error "Invalid JSON" sin detalles internos de Gson
- [x] MqttTopics: allData, isData y clientResponse
- [x] MqttConsoleClient: cliente MQTT de consola (datos + menú de peticiones)
- [x] Probar el cliente de consola (también los dos a la vez

## 5. Correo (solo lectura)
- [x] Cuenta de correo del servicio (contraseña de aplicación)
- [x] MailRequest: formato de la petición en el asunto
- [x] MailReader: POP3 o IMAP, no procesar dos veces el mismo mensaje
- [x] Distinguir peticiones de respuestas (una o dos direcciones)
- [x] MailSender: MIME multiparte (texto + un adjunto JSON/XML por estación)
- [x] MailGateway: hilo que revisa el buzón periódicamente
- [x] Probar enviando un correo real

## 6. Pruebas generales
- [x] Tres servidores + pasarela + todos los accesos a la vez
- [x] Cambio de parámetros por REST y MQTT reflejado en HTTP y correo
- [x] Generar logs

## 7. Opcionales (decidir)
- [x] POP3 e IMAP configurables
- [x] REST con métodos HTTP adecuados (GET / POST / PUT)
- [x] Servicio JAX-RS / Jersey en otro puerto
- [x] MQTT con usuario/contraseña y TLS

## 8. Entrega
- [x] Javadoc de las clases nuevas y modificadas
- [x] Memoria (formato P1/P2)
- [ ] Vídeo
- [ ] Zip: doc/, logs/, src/, pom.xml (+ cert/server.pfx a mano)

## 9. Después de entregar
- [ ] Borrar y recrear el repo en GitHub como público