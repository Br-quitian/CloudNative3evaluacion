Transacción — entrega integrada
Proyecto académico Java 21 / Spring Boot 4.1.2 + React/TypeScript. Se integró lo necesario de src.zipy front.zipsobre la funcionalidad Kafka de transaccion.rar.

transaccion: API, entidades/repositorio PostgreSQL, outbox, productor/consumidor Kafka y RabbitMQ, alertas Kafka Streams y DLQ.
kafka-admin: microservicio HTTP que usa Kafka Admin para crear, modificar y eliminar temas/configuraciones.
rabbit-admin: microservicio HTTP para crear/eliminar colas, intercambios y enlaces mediante RabbitMQ Management.
shared: validación de JWT Cognito, roles, CORS y respuestas de error.
frontend: iniciar sesión Cognito PKCE, transacciones, detalle y administradores.
compose.yml: ZooKeeper + 3 brokers Kafka + Kafka UI + clúster RabbitMQ de 3 nodos; PostgreSQL local y aplicaciones por perfiles.
No se requiere el código completo de FSTP. No se incluyen Visa, Mercado Pago, SQS, tarjetas, transferencias bancarias, secretos ni configuraciones de producción del material recibido.

1. Requisitos
Docker Engine/Desktop con Compose v2, Python 3 y acceso de red para descargar imágenes. Para ejecutar fuera de Docker: JDK 21 completo y Node >=22.12. El envoltorio incluye Maven; No hace falta Maven global. El clúster completo utiliza varios GB de RAM: reserva memoria suficiente en Docker/WSL y cierra aplicaciones pesadas.

Descomprima este ZIP en una carpeta nueva . Es un proyecto multimódulo Maven; no hay copias su srcencima del proyecto anterior. Conserva tu laboratorio mTLS original por separado.

2. Configurar Cognito (IDaaS)
Usa un User Pool de laboratorio y una App Client pública sin client secret , con Authorization Code y PKCE. Un App Client confidencial del BFF de FSTP no sirve directamente para este SPA.

En la configuración de inicio de sesión del App Client:

Devolución de llamada permitida: http://localhost:5173/auth/callback.
Cierre de sesión permitido: http://localhost:5173/.
Ámbitos: openid, email, profile.
Proveedor Cognito User Pool habilitado y dominio de Managed Login/Hosted UI configurado.
Crea usuarios de prueba y grupos TX_ADMIN , TX_USER , TX_READER . Asigne el usuario administrador a TX_ADMIN.
Grupo	Permisos
TX_READER	Consultar sus propias transacciones
TX_USER	Registrar y consultar sus propias transacciones
TX_ADMIN	Consultar todas, registrar y administrar recursos del laboratorio.
Backend: valida firma RS256, emitr, expiración, presencia de sub/ iat/ exp, token_use=accessy client_idpermitido. Los roles provienen de cognito:groupsfirmados. Se envía access_token , no id_token. Spring Security incorpora el filtro Bearer JWT; no se reemplaza por decodificación manual sin firma.

Frontend: oidc-client-ts ejecuta Código de autorización + PKCE. El usuario/token se conserva en sessionStorage de la pestaña; al vencer solicita iniciar sesión de nuevo. No hay token de demostración ni un modo que omita seguridad. El frontend recibido usaba BFF/cookie; esta entrega utiliza JWT Bearer directo para ajustarse al enunciado. El login real solo puede verificarse una vez configurado tu pool.

3. Variables preparatorias
Desde la raíz:

 En su defecto es mejor solo crear el .env y rellenarlo manualmente, no existe ese .sh

bash init-env.sh  
Este comando crea .envcon contraseñas aleatorias y conserva un archivo ya existente. Edita:

COGNITO_ISSUER=https://cognito-idp.sa-east-1.amazonaws.com/TU_POOL
COGNITO_CLIENT_IDS=TU_APP_CLIENT_PUBLICO
COGNITO_DOMAIN=https://TU_DOMINIO.auth.sa-east-1.amazoncognito.com
CORS_ORIGINS=http://localhost:5173
COGNITO_ISSUERes la URL del pool, no el dominio del formulario de inicio de sesión. Para esta entrega usa un solo ID de cliente: el SPA necesita uno. Los servicios admiten una lista separada por comas si posteriormente separas clientes.

Nunca utiliza datos de conexión de la BD productiva de FSTP para estas pruebas. Las migraciones crean una tabla nueva y los scripts insertan datos de laboratorio.

4. Arrancar todo con PostgreSQL local
docker compose -f compose.yml --profile local-db up -d
docker compose -f compose.yml --profile local-db exec postgres pg_isready -U transaccion -d transaccion
docker compose -f compose.yml --profile local-db --profile app config --quiet
docker compose -f compose.yml --profile local-db --profile app up -d --build
docker compose -f compose.yml --profile local-db --profile app ps
docker compose -f compose.yml logs -f --tail=80 transaccion kafka-admin rabbit-admin
El primer comando levanta infraestructura; Si pg_isreadytodavía informa que no acepta conexiones, espere a que PostgreSQL esté listo antes del segundo arranque. rabbit-readyespere tres nodos conectados antes de iniciar los servicios que dependen de RabbitMQ. Que los contenedores respondan al healthcheck no sustituye la prueba de publicación/consumo.

Componente	URL/puerto local
Frontend	http://localhost:5173
Transacciones de API	http://localhost:8081
API de administración de Kafka	http://localhost:8082
API de administración de Rabbit	http://localhost:8083
Interfaz de usuario de Kafka	http://localhost:8080
Administración de RabbitMQ	http://localhost:15672
Brokers Kafka	localhost:29092, localhost:29093, localhost:29094
Nodos RabbitMQ AMQP	localhost:5672, localhost:5673, localhost:5674
PostgreSQL local	localhost:5432
Los puertos publicados están limitados a loopback para el laboratorio. Este Compose usa Kafka PLAINTEXT dentro de Docker y no reemplaza el Compose mTLS anterior. Las interfaces Kafka UI y Rabbit Management son herramientas de infraestructura; las API administrativas propias están protegidas con JWT.

Verifica contenedores:

docker compose -f compose.yml exec rabbit1 rabbitmqctl cluster_status
docker compose -f compose.yml exec kafka1 kafka-topics --bootstrap-server kafka1:9092 --describe --topic banco-transacciones
Deben aparecer tres nodos RabbitMQ y tres réplicas por partición Kafka. Los datos están en volúmenes; No hay usos down -vsi deseas conservarlos.

5. Usar la nube PostgreSQL (requisito de la pausa)
La base local permite desarrollar, pero no acreditada integración en la nube . Crea una base PostgreSQL dedicada al laboratorio, habilita acceso de red desde tu equipo/entorno Docker y descarga la CA oficial del proveedor.

Guarda la CA pública como secrets/db-ca.pem. Es .env:

DB_URL=jdbc:postgresql://HOST_CLOUD:5432/transaccion?sslmode=verify-full&sslrootcert=/app/certs/db-ca.pem
DB_USER=USUARIO_CLOUD
DB_PASSWORD=CONTRASENA_CLOUD
Luego:

docker compose -f compose.yml -f compose.cloud.yml --profile app config --quiet
docker compose -f compose.yml -f compose.cloud.yml --profile app up -d --build
No hay activos local-dben este caso. Ruta migratoria ejecuta V1__transacciones.sql; Hibernar valida el esquema ( ddl-auto=validate). Para probar la nube, crea una transacción desde la web y verifica en el proveedor:

SELECT id, usuario, monto, kafka_consumed, rabbit_consumed, created_at
FROM transacciones ORDER BY created_at DESC LIMIT 10;
No se conectó a ninguna cuenta nube durante la preparación. La disponibilidad, red, CA, usuario, permisos y acceso efectivo a tu base deben comprobarse en tu entorno.

6. Compilar y ejecutar en WSL sin contenerizar Java/React
Primero configura .envy levanta infraestructura:

docker compose -f compose.yml --profile local-db up -d
./mvnw -B -ntp clean verify
cd frontend
npm ci
npm run build
cp .env.example .env
Completo VITE_COGNITO_*en frontend/.env. Son valores públicos de configuración, nunca un cliente secreto. Vuelve a la raíz y usa una terminal por servicio:

set -a
source .env
set +a
# Solo para DB local desde WSL:
export DB_URL=jdbc:postgresql://localhost:5432/transaccion
java -jar transaccion/target/transaccion-1.0.0.jar
Otras dos terminales, cargando las mismas variables:

java -jar kafka-admin/target/kafka-admin-1.0.0.jar
java -jar rabbit-admin/target/rabbit-admin-1.0.0.jar
Para React:

cd frontend
npm run dev
No ejecutes los mismos servicios simultáneamente con perfil appy desde Java: los puertos colisionarían. Los proxies Vite apuntan a 8081/8082/8083. El frontend empaquetado en Docker usa Nginx con rutas equivalentes.

7. Flujo de transacciones
Inicie sesión Cognito y JWT Bearer en la llamada.
POST /api/transaccionesvalida datos y una clave de idempotencia. Guarda entidad y estado pendiente en la misma fila/operación de BD; devuelve 202 Aceptado .
Un despachador público banco-transacciones(Kafka) y tx.eventsuna clave de enrutamiento transaction.created(RabbitMQ).
Se espera confirmación de cada corredor; solo ese transporte se marca como publicado.
Cada consumidor marca su recepción idempotentemente en PostgreSQL. Kafka Streams genera alertas de monto >10000 en banco-alertas.
La web consulta el estado cada 5 segundos: PENDIENTE → EN COLA → PROCESADO.
Si un corredor no está disponible, la fila permanece pendiente y se reintenta con espera de hasta 60 segundos. Una confirmación perdida puede producir una reentrega; el consumidor es idempotente por UUID. No hay una transacción distribuida entre PostgreSQL, Kafka y RabbitMQ. Este laboratorio no mueve dinero ni ofrece garantía de exactamente una vez entre los tres sistemas.

Los mensajes Kafka que fallan en el oyente se reintentan hasta tres veces y se publican en <topic>.DLTcon log. Kafka Streams manda JSON inválido a banco-transacciones.DLT; el oyente y Streams son consumidores independientes, por lo que un mensaje inválido puede generar dos entradas DLT. Rabbit rechaza mensajes inválidos/fallos de procesamiento sin requeue; el DLX los dirige a tx.transactions.dlqy registra el fallo. El DLQ queda disponible para inspección; no se vacía automáticamente. Con todos los brokers caídos no es posible publicar a su DLQ: el outbox conserva las publicaciones pendientes.

8. rizo, cartero e insomnio
Inicia sesión en la web. Obtén el token de acceso para las pruebas desde las herramientas de desarrollo de tu sesión (no lo pegues en README, repositorio ni capturas). En fiesta:

read -rs -p 'Access token: ' TOKEN
export TOKEN
curl -i http://localhost:8081/api/transacciones   -H "Authorization: Bearer $TOKEN"

curl -i -X POST http://localhost:8081/api/transacciones   -H "Authorization: Bearer $TOKEN"   -H 'Content-Type: application/json'   -H 'Idempotency-Key: prueba-docente-001'   -d '{"usuario":"demo","monto":"12000.00","origen":"APP"}'
Repetir el mismo cuerpo y clave devuelve la misma transacción; cambie el cuerpo conservando la clave devuelve 409. Guarde el UUID devuelto y consulte GET /api/transacciones/{id}. POST /api/transacciones un alias compatible, con las mismas validaciones y clave obligatoria.

En Cartero/Insomnio: Autorización → Token al portador; Cuerpo → JSON; agrega Idempotency-Key. El éxito inicial es 202, no confirma aún el consumo. Sin JWT: 401. Token válido sin rol suficiente: 403. Datos inválidos: 400.

POST /messagesTambién se conserva para mensajes JSON { "message": "hola" }publicados en emailss, con consumidor y emailss.DLT. El antiguo generador GET /apit/startfue retirado de la entrega para no publicar cargas masivas mediante GET.

9. Administradores
Las API son microservicios propios, además de las interfaces de infraestructura. Las mutaciones requieren TX_ADMIN y nombres que comienzan por tx.lab.; protejan los recursos internos de la aplicación.

Servicio	Método y ruta	Función
Kafka: 8082	GET /api/admin/kafka/brokers	Agentes
Kafka	GET /api/admin/kafka/topics	Temas
Kafka	GET /api/admin/kafka/topics/{name}/configs	Configuraciones
Kafka	POST /api/admin/kafka/topics	Crear tema
Kafka	PATCH /api/admin/kafka/topics/{name}	Aumentar particiones y cambiar configuraciones.
Kafka	ELIMINAR /api/admin/kafka/topics/{name}/configs/{key}	Eliminar override y heredar configuración del broker
Kafka	ELIMINAR /api/admin/kafka/topics/{name}	Eliminar tema
Conejo: 8083	GET /api/admin/rabbit/resources	Colas/intercambios/enlaces
Conejo	POST /api/admin/rabbit/queues	Crear cola quorum
Conejo	ELIMINAR /api/admin/rabbit/queues/{name}	Eliminar cola
Conejo	POST /api/admin/rabbit/exchanges	Crear intercambio
Conejo	ELIMINAR /api/admin/rabbit/exchanges/{name}	Eliminar intercambio
Conejo	POST /api/admin/rabbit/bindings	Crear enlace
Conejo	ELIMINAR /api/admin/rabbit/bindings?exchange=…&queue=…&propertiesKey=…	Eliminar enlace
Kafka acepta retention.ms, retention.bytes, segment.ms, segment.bytes, cleanup.policyy min.insync.replicas. No permite disminuir particiones. Las modificaciones de particiones y configuraciones son operaciones independientes: consulte el estado si una respuesta es incierta. propertiesKeyde Rabbit debe tomarse de la lista de encuadernaciones; No presupongas que siempre equivalga a una clave de enrutamiento.

10. Pruebas para la entrega
se puede probar el enviado de 10000 transacciones con el LoadTestController, le cree su propio .jsx y su boton para que aparezca en la lista principal(home)
Los tests Playwright usan respuestas simuladas para comprobar interfaz y contratos; No prueben un inicio de sesión real . smoke.pyrequiere TOKEN de un TX_ADMIN real, servicios arrancados y acceso a la nube si quieres acreditar ese requisito. Crea y elimina recursos temporales tx.lab.smoke-*; conserva una transacción como evidencia. smoke-dlq.pyintroduzca mensajes inválidos únicamente en el clúster local definido aquí.

Consulta docs/VALIDACION.mdpara los resultados realmente obtenidos y docs/CUMPLIMIENTO.mdpara la correspondencia con la pausa.

11. Entrega limpia a Git/docente
El ZIP incluye solo código, configuración de ejemplo, pruebas y documentación. .gitignoreexcluye dependencias, builds y secretos, y conserva los scripts necesarios . .env.exampley package-lock.jsonsí se versionan.

Puedes subir el conjunto como monorepositorio: frontend/y los cuatro módulos Maven quedan separados. Si tu docente exige repositorios distintos, extrae frontend/a uno y el resto a otro, adaptando el contexto de construcción del Compose; no basta con mover carpetas sin actualizar rutas.

No incluyen .env, secrets/, target/, node_modules/, certificados privados ni contraseñas. Las credenciales de laboratorio se generan en la máquina de quien ejecuta.
