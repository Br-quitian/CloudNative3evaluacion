# Transacción — entrega integrada

Proyecto académico Java 21 / Spring Boot 4.1.2 + React/TypeScript. Se integró lo necesario de `src.zip` y `front.zip` sobre la funcionalidad Kafka de `transaccion.rar`.

- `transaccion`: API, entidades/repositorio PostgreSQL, outbox, productor/consumidor Kafka y RabbitMQ, alertas Kafka Streams y DLQ.
- `kafka-admin`: microservicio HTTP que usa Kafka Admin para crear, modificar y eliminar tópicos/configuraciones.
- `rabbit-admin`: microservicio HTTP para crear/eliminar colas, exchanges y bindings mediante RabbitMQ Management.
- `shared`: validación de JWT Cognito, roles, CORS y respuestas de error.
- `frontend`: login Cognito PKCE, transacciones, detalle y administradores.
- `compose.yml`: ZooKeeper + 3 brokers Kafka + Kafka UI + clúster RabbitMQ de 3 nodos; PostgreSQL local y aplicaciones por perfiles.

No se requiere el código completo de FSTP. No se incluyeron Visa, Mercado Pago, SQS, tarjetas, transferencias bancarias, secretos ni configuraciones de producción del material recibido.

## 1. Requisitos

Docker Engine/Desktop con Compose v2, Python 3 y acceso de red para descargar imágenes. Para ejecutar fuera de Docker: JDK 21 completo y Node >=22.12. El wrapper incluye Maven; no hace falta Maven global. El clúster completo usa varios GB de RAM: reserva memoria suficiente en Docker/WSL y cierra aplicaciones pesadas.

Descomprime este ZIP en **una carpeta nueva**. Es un proyecto Maven multimódulo; no copies su `src` encima del proyecto anterior. Conserva tu laboratorio mTLS original por separado.

## 2. Configurar Cognito (IDaaS)

Usa un User Pool de laboratorio y un **App Client público sin client secret**, con Authorization Code y PKCE. Un App Client confidencial del BFF de FSTP no sirve directamente para esta SPA.

En la configuración de login del App Client:

- Callback permitido: `http://localhost:5173/auth/callback`.
- Logout permitido: `http://localhost:5173/`.
- Scopes: `openid`, `email`, `profile`.
- Proveedor Cognito User Pool habilitado y dominio de Managed Login/Hosted UI configurado.
- Crea usuarios de prueba y grupos **TX_ADMIN**, **TX_USER**, **TX_READER**. Asigna el usuario administrador a TX_ADMIN.

| Grupo | Permisos |
|---|---|
| TX_READER | Consultar sus propias transacciones |
| TX_USER | Registrar y consultar sus propias transacciones |
| TX_ADMIN | Consultar todas, registrar y administrar recursos del laboratorio |

Backend: valida firma RS256, issuer, expiración, presencia de `sub`/`iat`/`exp`, `token_use=access` y `client_id` permitido. Los roles provienen de `cognito:groups` firmados. Se envía **access_token**, no id_token. Spring Security incorpora el filtro Bearer JWT; no se reemplaza por decodificación manual sin firma.

Frontend: oidc-client-ts ejecuta Authorization Code + PKCE. El usuario/token se conserva en sessionStorage de la pestaña; al vencer solicita login de nuevo. No hay token de demostración ni un modo que omita seguridad. El frontend recibido usaba BFF/cookie; esta entrega utiliza JWT Bearer directo para ajustarse al enunciado. El login real solo puede verificarse una vez configurado tu pool.

## 3. Preparar variables

Desde la raíz:

```bash
 En su defecto es mejor solo crear el .env y rellenarlo manualmente, no existe ese .sh

bash init-env.sh  
```

Este comando crea `.env` con contraseñas aleatorias y conserva un archivo ya existente. Edita:

```dotenv
COGNITO_ISSUER=https://cognito-idp.sa-east-1.amazonaws.com/TU_POOL
COGNITO_CLIENT_IDS=TU_APP_CLIENT_PUBLICO
COGNITO_DOMAIN=https://TU_DOMINIO.auth.sa-east-1.amazoncognito.com
CORS_ORIGINS=http://localhost:5173
```

`COGNITO_ISSUER` es la URL del pool, no el dominio del formulario de login. Para esta entrega usa un solo client ID: la SPA necesita uno. Los servicios admiten una lista separada por comas si posteriormente separas clientes.

Nunca uses datos de conexión de la BD productiva de FSTP para estas pruebas. Las migraciones crean una tabla nueva y los scripts insertan datos de laboratorio.

## 4. Arrancar todo con PostgreSQL local

```bash
docker compose -f compose.yml --profile local-db up -d
docker compose -f compose.yml --profile local-db exec postgres pg_isready -U transaccion -d transaccion
docker compose -f compose.yml --profile local-db --profile app config --quiet
docker compose -f compose.yml --profile local-db --profile app up -d --build
docker compose -f compose.yml --profile local-db --profile app ps
docker compose -f compose.yml logs -f --tail=80 transaccion kafka-admin rabbit-admin
```

El primer comando levanta infraestructura; si `pg_isready` todavía informa que no acepta conexiones, espera a que PostgreSQL esté listo antes del segundo arranque. `rabbit-ready` espera tres nodos conectados antes de iniciar los servicios que dependen de RabbitMQ. Que los contenedores respondan al healthcheck no sustituye la prueba de publicación/consumo.

| Componente | URL/puerto local |
|---|---|
| Frontend | http://localhost:5173 |
| API transacciones | http://localhost:8081 |
| Kafka admin API | http://localhost:8082 |
| Rabbit admin API | http://localhost:8083 |
| Kafka UI | http://localhost:8080 |
| RabbitMQ Management | http://localhost:15672 |
| Brokers Kafka | localhost:29092, localhost:29093, localhost:29094 |
| Nodos RabbitMQ AMQP | localhost:5672, localhost:5673, localhost:5674 |
| PostgreSQL local | localhost:5432 |

Los puertos publicados están limitados a loopback para el laboratorio. Este Compose usa Kafka PLAINTEXT dentro de Docker y no reemplaza el Compose mTLS previo. Las interfaces Kafka UI y Rabbit Management son herramientas de infraestructura; las APIs administrativas propias están protegidas con JWT.

Verifica clústeres:

```bash
docker compose -f compose.yml exec rabbit1 rabbitmqctl cluster_status
docker compose -f compose.yml exec kafka1 kafka-topics --bootstrap-server kafka1:9092 --describe --topic banco-transacciones
```

Deben aparecer tres nodos RabbitMQ y tres réplicas por partición Kafka. Los datos están en volúmenes; no uses `down -v` si deseas conservarlos.

## 5. Usar PostgreSQL cloud (requisito de la pauta)

La base local permite desarrollar, pero **no acredita integración cloud**. Crea una base PostgreSQL dedicada al laboratorio, habilita acceso de red desde tu equipo/entorno Docker y descarga la CA oficial del proveedor.

Guarda la CA pública como `secrets/db-ca.pem`. En `.env`:

```dotenv
DB_URL=jdbc:postgresql://HOST_CLOUD:5432/transaccion?sslmode=verify-full&sslrootcert=/app/certs/db-ca.pem
DB_USER=USUARIO_CLOUD
DB_PASSWORD=CONTRASENA_CLOUD
```

Luego:

```bash
docker compose -f compose.yml -f compose.cloud.yml --profile app config --quiet
docker compose -f compose.yml -f compose.cloud.yml --profile app up -d --build
```

No actives `local-db` en este caso. Flyway ejecuta `V1__transacciones.sql`; Hibernate valida el esquema (`ddl-auto=validate`). Para probar cloud, crea una transacción desde la web y verifica en el proveedor:

```sql
SELECT id, usuario, monto, kafka_consumed, rabbit_consumed, created_at
FROM transacciones ORDER BY created_at DESC LIMIT 10;
```

No se conectó a ninguna cuenta cloud durante la preparación. La disponibilidad, red, CA, usuario, permisos y acceso efectivo a tu base deben comprobarse en tu entorno.

## 6. Compilar y ejecutar en WSL sin contenerizar Java/React

Primero configura `.env` y levanta infraestructura:

```bash
docker compose -f compose.yml --profile local-db up -d
./mvnw -B -ntp clean verify
cd frontend
npm ci
npm run build
cp .env.example .env
```

Completa `VITE_COGNITO_*` en `frontend/.env`. Son valores públicos de configuración, nunca un client secret. Vuelve a la raíz y usa una terminal por servicio:

```bash
set -a
source .env
set +a
# Solo para DB local desde WSL:
export DB_URL=jdbc:postgresql://localhost:5432/transaccion
java -jar transaccion/target/transaccion-1.0.0.jar
```

Otras dos terminales, cargando las mismas variables:

```bash
java -jar kafka-admin/target/kafka-admin-1.0.0.jar
```

```bash
java -jar rabbit-admin/target/rabbit-admin-1.0.0.jar
```

Para React:

```bash
cd frontend
npm run dev
```

No ejecutes los mismos servicios simultáneamente con perfil `app` y desde Java: los puertos colisionarían. Los proxies Vite apuntan a 8081/8082/8083. El frontend empaquetado en Docker usa Nginx con rutas equivalentes.

## 7. Flujo de transacciones

1. Login Cognito y JWT Bearer en la llamada.
2. `POST /api/transacciones` valida datos y una clave de idempotencia. Guarda entidad y estado pendiente en la misma fila/operación de BD; devuelve **202 Accepted**.
3. Un dispatcher publica a `banco-transacciones` (Kafka) y `tx.events` con routing key `transaction.created` (RabbitMQ).
4. Se espera confirmación de cada broker; solo ese transporte se marca como publicado.
5. Cada consumidor marca su recepción idempotentemente en PostgreSQL. Kafka Streams genera alertas de monto >10000 en `banco-alertas`.
6. La web consulta el estado cada 5 segundos: PENDING → QUEUED → PROCESSED.

Si un broker no está disponible, la fila permanece pendiente y se reintenta con espera de hasta 60 segundos. Una confirmación perdida puede producir una reentrega; el consumidor es idempotente por UUID. No hay una transacción distribuida entre PostgreSQL, Kafka y RabbitMQ. Este laboratorio no mueve dinero ni ofrece garantía de exactly-once entre los tres sistemas.

Los mensajes Kafka que fallan en el listener se reintentan hasta tres veces y se publican en `<topic>.DLT` con log. Kafka Streams manda JSON inválido a `banco-transacciones.DLT`; el listener y Streams son consumidores independientes, por lo que un mensaje inválido puede generar dos entradas DLT. Rabbit rechaza mensajes inválidos/fallos de procesamiento sin requeue; el DLX los dirige a `tx.transactions.dlq` y registra el fallo. La DLQ queda disponible para inspección; no se vacía automáticamente. Con todos los brokers caídos no es posible publicar a su DLQ: el outbox conserva las publicaciones pendientes.

## 8. curl, Postman e Insomnia

Inicia sesión en la web. Obtén el access token para las pruebas desde las herramientas de desarrollo de tu sesión (no lo pegues en README, repositorio ni capturas). En Bash:

```bash
read -rs -p 'Access token: ' TOKEN
export TOKEN
curl -i http://localhost:8081/api/transacciones   -H "Authorization: Bearer $TOKEN"

curl -i -X POST http://localhost:8081/api/transacciones   -H "Authorization: Bearer $TOKEN"   -H 'Content-Type: application/json'   -H 'Idempotency-Key: prueba-docente-001'   -d '{"usuario":"demo","monto":"12000.00","origen":"APP"}'
```

Repetir el mismo cuerpo y clave devuelve la misma transacción; cambiar el cuerpo conservando la clave devuelve 409. Guarda el UUID devuelto y consulta `GET /api/transacciones/{id}`. `POST /api/transaccion` es un alias compatible, con las mismas validaciones y clave obligatoria.

En Postman/Insomnia: Authorization → Bearer Token; Body → JSON; agrega `Idempotency-Key`. El éxito inicial es 202, no confirma aún el consumo. Sin JWT: 401. Token válido sin rol suficiente: 403. Datos inválidos: 400.

`POST /messages` también se conserva para mensajes JSON `{ "message": "hola" }` publicados en `emailss`, con consumidor y `emailss.DLT`. El antiguo generador GET `/apit/start` fue retirado de la entrega para no publicar cargas masivas mediante GET.

## 9. Administradores

Las APIs son microservicios propios, además de las interfaces de infraestructura. Las mutaciones requieren TX_ADMIN y nombres que comiencen por `tx.lab.`; protegen los recursos internos de la aplicación.

| Servicio | Método y ruta | Función |
|---|---|---|
| Kafka :8082 | GET /api/admin/kafka/brokers | Brokers |
| Kafka | GET /api/admin/kafka/topics | Tópicos |
| Kafka | GET /api/admin/kafka/topics/{name}/configs | Configuraciones |
| Kafka | POST /api/admin/kafka/topics | Crear tópico |
| Kafka | PATCH /api/admin/kafka/topics/{name} | Aumentar particiones y cambiar configs |
| Kafka | DELETE /api/admin/kafka/topics/{name}/configs/{key} | Eliminar override y heredar configuración del broker |
| Kafka | DELETE /api/admin/kafka/topics/{name} | Eliminar tópico |
| Rabbit :8083 | GET /api/admin/rabbit/resources | Colas/exchanges/bindings |
| Rabbit | POST /api/admin/rabbit/queues | Crear cola quorum |
| Rabbit | DELETE /api/admin/rabbit/queues/{name} | Eliminar cola |
| Rabbit | POST /api/admin/rabbit/exchanges | Crear exchange |
| Rabbit | DELETE /api/admin/rabbit/exchanges/{name} | Eliminar exchange |
| Rabbit | POST /api/admin/rabbit/bindings | Crear binding |
| Rabbit | DELETE /api/admin/rabbit/bindings?exchange=…&queue=…&propertiesKey=… | Eliminar binding |

Kafka acepta `retention.ms`, `retention.bytes`, `segment.ms`, `segment.bytes`, `cleanup.policy` y `min.insync.replicas`. No permite disminuir particiones. Las modificaciones de particiones y configs son operaciones independientes: consulta el estado si una respuesta es incierta. `propertiesKey` de Rabbit debe tomarse de la lista de bindings; no presupongas que siempre equivale a routing key.

## 10. Pruebas para la entrega

```bash
se puede probar el enviado de 10000 transacciones con el LoadTestController, le cree su propio .jsx y su boton para que aparezca en la lista principal(home)

```

Los tests Playwright usan respuestas simuladas para comprobar interfaz y contratos; **no prueban un login real**. `smoke.py` requiere TOKEN de un TX_ADMIN real, servicios arrancados y acceso cloud si quieres acreditar ese requisito. Crea y elimina recursos temporales `tx.lab.smoke-*`; conserva una transacción como evidencia. `smoke-dlq.py` introduce mensajes inválidos únicamente en el clúster local definido aquí.

Consulta `docs/VALIDACION.md` para los resultados realmente obtenidos y `docs/CUMPLIMIENTO.md` para la correspondencia con la pauta.

## 11. Entrega limpia a Git/docente

El ZIP incluye solo código, configuración de ejemplo, pruebas y documentación. `.gitignore` excluye dependencias, builds y secretos, y **conserva los scripts necesarios**. `.env.example` y `package-lock.json` sí se versionan.

Puedes subir el conjunto como monorepositorio: `frontend/` y los cuatro módulos Maven quedan separados. Si tu docente exige repositorios distintos, extrae `frontend/` a uno y el resto a otro, adaptando el contexto de construcción del Compose; no basta con mover carpetas sin actualizar rutas.

No incluir `.env`, `secrets/`, `target/`, `node_modules/`, certificados privados ni contraseñas. Las credenciales de laboratorio se generan en la máquina de quien ejecuta.
