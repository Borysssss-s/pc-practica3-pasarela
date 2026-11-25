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
- [ ] HttpRequest y HttpResponse (desde Peticion/Respuesta de la P1)
- [ ] ConnectionHandler (un hilo por conexión)
- [ ] HttpGateway (puerto 8080)
- [ ] HttpsGateway (puerto 8443, TLS)
- [ ] Router
- [ ] HtmlPages: index.html (enlaces HTTP, REST y datos MQTT)
- [ ] HtmlPages: mostrar_datos.html
- [ ] Probar desde el navegador (HTTP y HTTPS)

## 3. API REST (lectura y escritura, solo JSON)
- [ ] RestHandler: /apirest/muestra_valores
- [ ] RestHandler: /apirest/cambia_parametro (freq, encoding, variable, unit)
- [ ] Errores también en JSON
- [ ] Probar desde el navegador

## 4. MQTT (lectura y escritura)
- [ ] Instalar y arrancar Mosquitto en localhost
- [ ] MqttTopics (prefijo propio, datos, control, estado)
- [ ] MqttGateway: publicar datos como retained
- [ ] MqttGateway: atender peticiones de control con QoS 1
- [ ] requestId + topic de respuesta, id de cliente único
- [ ] Probar con mosquitto_sub / mosquitto_pub

## 5. Correo (solo lectura)
- [ ] Cuenta de correo del servicio (contraseña de aplicación)
- [ ] MailRequest: formato de la petición en el asunto
- [ ] MailReader: POP3 o IMAP, no procesar dos veces el mismo mensaje
- [ ] Distinguir peticiones de respuestas (una o dos direcciones)
- [ ] MailSender: MIME multiparte (texto + un adjunto JSON/XML por estación)
- [ ] MailGateway: hilo que revisa el buzón periódicamente
- [ ] Probar enviando un correo real

## 6. Pruebas generales
- [ ] Tres servidores + pasarela + todos los accesos a la vez
- [ ] Cambio de parámetros por REST y MQTT reflejado en HTTP y correo
- [ ] Generar logs

## 7. Opcionales (decidir)
- [ ] POP3 e IMAP configurables
- [ ] REST con métodos HTTP adecuados (GET / POST / PUT)
- [ ] Servicio JAX-RS / Jersey en otro puerto
- [ ] MQTT con usuario/contraseña y TLS

## 8. Entrega
- [ ] Javadoc de las clases nuevas y modificadas
- [ ] Memoria (formato P1/P2)
- [ ] Vídeo
- [ ] Zip: doc/, logs/, src/, pom.xml (+ cert/server.pfx a mano)

## 9. Después de entregar
- [ ] Borrar y recrear el repo en GitHub como público