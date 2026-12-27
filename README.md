<div align="center">

# 🌍 Pasarela de calidad del aire

**Middleware multiprotocolo sobre una red de estaciones meteorológicas UDP**

Acceso por **HTTP/HTTPS**, **API REST**, **JAX-RS**, **correo electrónico** y **MQTT** a los datos de tres estaciones que difunden por broadcast, con control remoto de cada una.

![Java](https://img.shields.io/badge/Java-8%2B-ED8B00?logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3-C71A36?logo=apachemaven&logoColor=white)
![MQTT](https://img.shields.io/badge/MQTT-Paho%201.2.5-660066?logo=mqtt&logoColor=white)
![Mosquitto](https://img.shields.io/badge/Mosquitto-2.x%20TLS-3C5280?logo=eclipsemosquitto&logoColor=white)
![Jersey](https://img.shields.io/badge/JAX--RS-Jersey%202.41-2E7D32)
![JavaMail](https://img.shields.io/badge/JavaMail-IMAP%20%7C%20POP3%20%7C%20SMTP-EA4335?logo=gmail&logoColor=white)
![TLS](https://img.shields.io/badge/TLS-1.2-555555?logo=letsencrypt&logoColor=white)

*Práctica 3 · Programación para las Comunicaciones · Grado en Ingeniería Informática*

</div>

---

## 📑 Índice

- [Qué es](#-qué-es)
- [Características](#-características)
- [Arquitectura](#-arquitectura)
- [Puesta en marcha](#-puesta-en-marcha)
- [Uso de cada acceso](#-uso-de-cada-acceso)
  - [HTTP / HTTPS](#-http--https)
  - [API REST](#-api-rest)
  - [JAX-RS](#-jax-rs)
  - [Correo electrónico](#-correo-electrónico)
  - [MQTT](#-mqtt)
- [Direcciones y puertos](#-direcciones-y-puertos)
- [Hilos y concurrencia](#-hilos-y-concurrencia)
- [Seguridad](#-seguridad)
- [Estructura del proyecto](#-estructura-del-proyecto)
- [Tecnologías](#-tecnologías)
- [Autoría](#-autoría)

---

## 🧭 Qué es

Tres **servidores** simulan estaciones de medida y difunden cada segundo sus lecturas por **broadcast UDP**, codificadas en XML o JSON. La **pasarela** escucha esas tramas, guarda el último valor de cada estación y lo ofrece a través de cinco accesos distintos. Desde los accesos de escritura también se pueden **controlar los servidores**: cambiar la frecuencia de envío, la codificación, las unidades de una variable o activarlos y desactivarlos.

| Estación | Variables |
|:-:|---|
| **S1** | `temperatura` · `humedad` · `presion` |
| **S2** | `NO2` · `SO2` · `PM10` |
| **S3** | `O3` · `CO` · `viento` |

> Los servidores y el protocolo UDP proceden de la práctica 2 y no se han modificado. Todo lo nuevo de este proyecto está en los paquetes `pc.gateway` y `pc.mqttclient`.

---

## ✨ Características

### Accesos

| Acceso | Permisos | Cliente | Respuesta |
|---|:-:|---|---|
| 🌐 **HTTP / HTTPS** | Lectura | Navegador | Página HTML que se refresca sola |
| 🔌 **API REST** | Lectura y escritura | Navegador, `curl` | JSON |
| ☕ **JAX-RS** | Lectura y escritura | Navegador, `curl` | JSON |
| ✉️ **Correo** | Lectura | Cualquier cliente de correo | Texto + un adjunto JSON por estación |
| 📡 **MQTT** | Lectura y escritura | Cliente de consola propio | JSON |

### Más allá de lo básico

- 🔐 **MQTT seguro**: TLS en el puerto 8883 y usuario/contraseña; el bróker rechaza las conexiones anónimas.
- 📬 **IMAP o POP3**, a elegir en la configuración. Con IMAP los correos se marcan como leídos; con POP3 se recuerdan los `Message-ID` ya procesados. Ningún correo se procesa dos veces.
- 🧩 **REST orientado a recursos** con verbos adecuados: `GET` y `PUT` sobre `/estaciones/N`, y `405 Method Not Allowed` con cabecera `Allow`.
- ☕ **Servicio JAX-RS con Jersey** sobre Grizzly, con la misma API en otro puerto.
- 🖥️ **Cliente MQTT de consola** con menú interactivo y tema de respuesta privado.
- ✅ **Validación previa** de cada control: los parámetros incorrectos se rechazan con `400` antes de llegar al servidor.
- 🧯 **Errores en JSON** con su código HTTP: `400`, `404`, `405` y `504`.
- ⚙️ **Configuración externa** en `gateway.properties`. Si un acceso no puede arrancar, los demás siguen funcionando.

---

## 🏗️ Arquitectura

```mermaid
flowchart LR
    SRV["🛰️ Servidores<br/>S1 · S2 · S3"]

    subgraph GW["Pasarela"]
        direction LR
        BR["BroadcastReceiver"]
        ST[("LatestValuesStore")]
        HTTP["HTTP / HTTPS<br/>+ API REST"]
        JX["JAX-RS<br/>(Jersey)"]
        ML["MailGateway"]
        MQ["MqttGateway"]
        CS["ControlService<br/>+ ControlSender"]
    end

    NAV(["🌐 Navegador / curl"])
    MAIL(["✉️ Gmail"])
    BROKER(["📡 Mosquitto"])
    CLI(["🖥️ Cliente MQTT"])

    SRV -- "UDP broadcast :9876" --> BR
    BR --> ST
    ST --> HTTP & JX & ML
    ST -. "avisa" .-> MQ
    HTTP <--> NAV
    JX <--> NAV
    ML <-- "IMAP/POP3 · SMTP" --> MAIL
    MQ <-- "TLS :8883" --> BROKER <-- "TLS" --> CLI
    HTTP & JX & MQ -.-> CS
    CS -- "UDP :9877-9879" --> SRV
```

**Idea central:** el `BroadcastReceiver` guarda cada trama válida en `LatestValuesStore`, que es el centro de la pasarela.

- HTTP, REST, JAX-RS y correo **leen** del almacén cuando reciben una petición.
- MQTT, en cambio, implementa `DataListener` y el almacén le **avisa** de cada dato nuevo para publicarlo al momento (patrón observador).
- Todos los controles pasan por `ControlService`, que los valida, deduce su tipo y los envía con el `ControlSender` de la práctica 2, con reintentos y *timeout*.

<details>
<summary><b>📐 Diagrama de clases</b></summary>
<br/>

![Diagrama de clases](docs/img/diagrama-clases.png)

</details>

<details>
<summary><b>🔁 Secuencia de una petición de control por MQTT</b></summary>
<br/>

![Secuencia MQTT](docs/img/secuencia-mqtt.png)

</details>

---

## 🚀 Puesta en marcha

### Requisitos

- **JDK 8** o superior y **Maven 3**
- **Mosquitto 2.x**, para el acceso MQTT
- Una cuenta de **Gmail** con verificación en dos pasos y una *contraseña de aplicación*, para el acceso por correo

### 1. Clonar y compilar

```bash
git clone https://github.com/Borysssss-s/pc-practica3-pasarela.git
cd pc-practica3-pasarela
mvn compile
```

### 2. Certificado para HTTPS

El almacén de claves no está en el repositorio. Genera uno autofirmado en `cert/`:

```bash
keytool -genkeypair -alias server -keyalg RSA -keysize 2048 -validity 365 \
        -storetype PKCS12 -keystore cert/server.pfx -storepass <clave> \
        -dname "CN=localhost"
```

La `<clave>` tiene que coincidir con la que pongas en `gateway.properties`.

### 3. Bróker Mosquitto con TLS y usuarios

<details>
<summary><b>Generar los certificados y los usuarios</b></summary>
<br/>

```bash
# CA propia
openssl req -x509 -newkey rsa:2048 -nodes -days 365 \
        -keyout ca.key -out ca.crt -subj "/CN=PPC CA"

# Certificado del bróker firmado por la CA
echo "subjectAltName=DNS:localhost,IP:127.0.0.1" > san.ext
openssl req -newkey rsa:2048 -nodes -keyout server.key -out server.csr -subj "/CN=localhost"
openssl x509 -req -in server.csr -CA ca.crt -CAkey ca.key -CAcreateserial \
        -out server.crt -days 365 -extfile san.ext

# Usuarios: uno para la pasarela y otro para el cliente
mosquitto_passwd -c passwd pasarela
mosquitto_passwd passwd cliente
```

</details>

Ejemplo de `mosquitto.conf`:

```conf
listener 8883
cafile    C:\mosquitto\certs\ca.crt
certfile  C:\mosquitto\certs\server.crt
keyfile   C:\mosquitto\certs\server.key
tls_version tlsv1.2

allow_anonymous false
password_file C:\mosquitto\passwd
```

Arranca el bróker:

```bash
mosquitto -c C:\mosquitto\mosquitto.conf -v
```

### 4. Configuración

```bash
cp src/main/resources/gateway.properties.example src/main/resources/gateway.properties
```

Rellena en `gateway.properties` la clave del almacén HTTPS, las credenciales MQTT (`pasarela` y `cliente`), la ruta a `ca.crt`, la cuenta de correo y su contraseña de aplicación. Ahí también se eligen los puertos y el protocolo de lectura del correo (`imap` o `pop3`).

> ⚠️ `gateway.properties` está en el `.gitignore`. No lo subas nunca: contiene contraseñas.

### 5. Ejecutar

Lanza cada proceso en su propia terminal, en este orden:

```bash
# Servidores (uno por terminal)
mvn -q exec:java -Dexec.mainClass=pc.server.Server -Dexec.args=1
mvn -q exec:java -Dexec.mainClass=pc.server.Server -Dexec.args=2
mvn -q exec:java -Dexec.mainClass=pc.server.Server -Dexec.args=3

# Pasarela: arranca todos los accesos a la vez
mvn -q exec:java -Dexec.mainClass=pc.client.Client

# (Opcional) cliente MQTT de consola
mvn -q exec:java -Dexec.mainClass=pc.mqttclient.MqttConsoleClient
```

> 💡 Desde Eclipse: `File → Import → Existing Maven Projects`. Después, `Run As → Java Application` sobre cada clase; los servidores llevan su número (1, 2 o 3) en `Program arguments`.

Si todo va bien, la pasarela muestra algo así:

```text
INFO: [HTTP] Listening on port 8080
INFO: [HTTPS] Listening on port 8443
INFO: [JAX-RS] Listening on http://localhost:8090/jaxrs/
INFO: [MQTT] Connected to ssl://localhost:8883, listening on ppc/meteo/+/control
INFO: [MAIL] Checking ppc.p3.btk@gmail.com via IMAP every 15 s
```

---

## 📖 Uso de cada acceso

### 🌐 HTTP / HTTPS

| URL | Contenido |
|---|---|
| `http://localhost:8080/` | Página índice con todos los puntos de acceso |
| `http://localhost:8080/mostrar_datos.html` | Últimos datos de cada estación |
| `https://localhost:8443/mostrar_datos.html` | Lo mismo, por TLS 1.2 |

La página se regenera en cada petición y se refresca sola cada 5 segundos. El servidor HTTP está escrito a mano sobre `ServerSocket` y procesa cada conexión en su propio hilo.

### 🔌 API REST

Base: `http://localhost:8080/apirest/`. Las respuestas, incluidos los errores, son siempre JSON.

| Método | Endpoint | Parámetros | Respuesta |
|:-:|---|---|---|
| `GET` | `muestra_valores` | `srv` *(opcional)* | Datos de todas las estaciones o de una |
| `GET` `POST` | `cambia_parametro` | `srv` y uno de: `freq` · `encoding` · `variable`+`unit` · `toggle` | Petición y respuesta del servidor |
| `GET` | `estaciones` | — | Datos de todas las estaciones |
| `GET` | `estaciones/N` | `N` en la ruta | Datos de la estación `N` |
| `PUT` | `estaciones/N` | Cuerpo JSON | Petición y respuesta del servidor |

```bash
# Consultar
curl http://localhost:8080/apirest/muestra_valores?srv=1

# Controlar (estilo del enunciado)
curl "http://localhost:8080/apirest/cambia_parametro?srv=1&freq=2"
curl "http://localhost:8080/apirest/cambia_parametro?srv=1&encoding=JSON"
curl "http://localhost:8080/apirest/cambia_parametro?srv=1&variable=temperatura&unit=degF"
curl "http://localhost:8080/apirest/cambia_parametro?srv=1&toggle"

# Controlar (orientado a recursos)
curl -X PUT -H "Content-Type: application/json" -d '{"freq":2}' \
     http://localhost:8080/apirest/estaciones/1
```

<details>
<summary><b>Ejemplo de respuesta de <code>cambia_parametro</code></b></summary>

```json
{
  "server": 1,
  "request": { "freq": "2" },
  "response": {
    "success": true,
    "description": "Frequency changed to 2 Hz",
    "type": "RESP",
    "serverId": 1,
    "timestamp": 1798195191961,
    "encoding": "XML"
  }
}
```

</details>

| Código | Cuándo |
|:-:|---|
| `400` | Parámetros que faltan o no son válidos |
| `404` | Endpoint o estación inexistente |
| `405` | Método no permitido (con cabecera `Allow`) |
| `504` | El servidor no responde tras 3 intentos |

### ☕ JAX-RS

La API orientada a recursos, implementada con **Jersey** en `http://localhost:8090/jaxrs/`:

```bash
curl http://localhost:8090/jaxrs/estaciones
curl http://localhost:8090/jaxrs/estaciones/2
curl -X PUT -H "Content-Type: application/json" -d '{"encoding":"JSON"}' \
     http://localhost:8090/jaxrs/estaciones/2
```

### ✉️ Correo electrónico

Envía un correo al buzón del servicio con uno de estos asuntos:

```text
PPC-METEO PETICION muestra_valores        → todas las estaciones
PPC-METEO PETICION muestra_valores 2      → solo la estación 2
```

La pasarela revisa el buzón periódicamente (cada 15 s por defecto) y responde al remitente con:

- **Asunto:** `PPC-METEO RESPUESTA muestra_valores`
- **Cuerpo:** un resumen legible de cada estación
- **Adjuntos:** un `estacionN.json` por estación, en un mensaje MIME *multipart*

### 📡 MQTT

Bróker: `ssl://localhost:8883`, con TLS y usuario/contraseña.

| Tema | Publica | QoS | Retenido | Contenido |
|---|:-:|:-:|:-:|---|
| `ppc/meteo/sN/<variable>` | Pasarela | 0 | ✅ | Último valor de la variable |
| `ppc/meteo/sN/control` | Cliente | 1 | — | Petición de control en JSON |
| `ppc/meteo/sN/estado` | Pasarela | — | — | Estado de la estación |
| `ppc/meteo/clientes/<id>/respuesta` | Pasarela | 1 | — | Respuesta privada a un cliente |

Al ser mensajes retenidos, un cliente que se suscribe recibe al momento el último valor sin esperar a la siguiente trama. Las peticiones llevan un `requestId` para emparejar cada respuesta con su petición:

```json
{
  "op": "cambia_parametro",
  "requestId": "8beae2c0",
  "clientId": "consola-f16b5574",
  "responseTopic": "ppc/meteo/clientes/consola-f16b5574/respuesta",
  "freq": "3"
}
```

El **cliente de consola** muestra los datos según llegan y abre un menú al pulsar Enter:

```text
=== MQTT CLIENT MENU ===
1. Show values
2. Change frequency
3. Change encoding (XML/JSON)
4. Change units
5. Toggle active
0. Exit
```

---

## 🔢 Direcciones y puertos

| Servicio | Dirección y puerto | Transporte | Tipo |
|---|---|:-:|:-:|
| Difusión de datos | `255.255.255.255:9876` | UDP | Fijo |
| Control de los servidores | `127.0.0.1:9877–9879` (9876 + N) | UDP | Fijo |
| Respuesta de los controles | Puerto efímero de la pasarela | UDP | Variable |
| HTTP y API REST | `localhost:8080` | TCP | Configurable |
| HTTPS | `localhost:8443` | TCP + TLS | Configurable |
| JAX-RS | `localhost:8090` | TCP | Configurable |
| Bróker MQTT | `localhost:8883` | TCP + TLS | Configurable |
| Lectura de correo | `imap.gmail.com:993` / `pop.gmail.com:995` | TCP + TLS | Configurable |
| Envío de correo | `smtp.gmail.com:587` | TCP + STARTTLS | Configurable |

---

## 🧵 Hilos y concurrencia

Cada acceso funciona en su propio hilo, así que uno lento (por ejemplo, el correo esperando a Gmail) no bloquea a los demás.

| Componente | Hilos | Modelo de E/S |
|---|---|---|
| `BroadcastReceiver` | 1 hilo | UDP bloqueante |
| HTTP / HTTPS | 1 de escucha + 1 por conexión | TCP bloqueante |
| JAX-RS | Pool de Grizzly | NIO no bloqueante |
| Correo | 1 hilo con sondeo periódico | IMAP/POP3 y SMTP síncronos |
| MQTT | Hilo de Paho + 1 hilo para peticiones | Asíncrono (publicación/suscripción) |

- `LatestValuesStore` usa `ConcurrentHashMap` y `CopyOnWriteArrayList`, así que se lee y se escribe sin bloqueos.
- `ControlService` está sincronizado para que dos controles simultáneos no se mezclen.
- Las peticiones MQTT se procesan fuera del hilo de Paho para no bloquear la recepción.

---

## 🔒 Seguridad

| Canal | Protección |
|---|---|
| HTTPS | TLS 1.2 con certificado propio (PKCS#12) |
| MQTT | TLS 1.2 + usuario/contraseña; sin acceso anónimo |
| Correo | IMAPS / POP3S para leer; SMTP con STARTTLS para enviar; contraseña de aplicación |
| Credenciales | En `gateway.properties`, fuera del repositorio |

Los certificados de este proyecto son **autofirmados y solo para pruebas en local**. Por eso el navegador muestra un aviso al entrar por HTTPS.

---

## 🗂️ Estructura del proyecto

```text
src/main/java/pc
├── common/              ← P2: modelo, protocolo, serialización XML/JSON y validación XSD
├── server/              ← P2: estaciones que difunden por UDP y atienden controles
├── client/              ← P2 adaptado: arranca la pasarela y alimenta el almacén
│   ├── Client.java
│   ├── BroadcastReceiver.java
│   └── ControlSender.java
├── gateway/             ← núcleo compartido por todos los accesos
│   ├── LatestValuesStore.java
│   ├── DataListener.java
│   ├── ControlService.java
│   ├── GatewayConfig.java
│   ├── http/            HttpGateway, HttpsGateway, ConnectionHandler, Router,
│   │                    HttpRequest, HttpResponse, HtmlPages
│   ├── rest/            RestHandler
│   ├── jaxrs/           JerseyGateway, StationsResource
│   ├── mail/            MailGateway, MailReader, MailSender, MailRequest
│   └── mqtt/            MqttGateway, MqttTopics, MqttSecurity
└── mqttclient/
    └── MqttConsoleClient.java

src/main/resources
├── gateway.properties.example
└── schemas/             XSD de validación de los mensajes
```

---

## 🛠️ Tecnologías

| Tecnología | Versión | Uso |
|---|:-:|---|
| Java | 8 | Lenguaje (objetivo de compilación) |
| Maven | 3 | Compilación y dependencias |
| GSON | 2.10.1 | Serialización JSON |
| Xerces | 2.12.2 | Parsers DOM/SAX y validación XSD |
| Eclipse Paho | 1.2.5 | Cliente MQTT |
| JavaMail | 1.6.2 | IMAP, POP3 y SMTP |
| Jersey + Grizzly | 2.41 | Servicio JAX-RS |
| Mosquitto | 2.x | Bróker MQTT |

---

## ✍️ Autoría

Desarrollado por **Boryslav Tkachuk** como práctica 3 de *Programación para las Comunicaciones*, sobre el sistema distribuido de la práctica 2.

Para el diseño, la implementación, la depuración, las pruebas y los diagramas he contado con la ayuda de **Claude (Anthropic)** como asistente. Todo el código se ha revisado, integrado y probado de forma manual.

<div align="center">
<br/>

*Proyecto académico, publicado con fines educativos.*

</div>
