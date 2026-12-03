# Inventario — Receta Ya

Microservicio REST para administrar medicamentos, sucursales y existencias. Usa H2 local, migraciones Flyway y JWT emitidos por Auth. En desarrollo escucha en `127.0.0.1:8080`.

## Relación con la evaluación

| Criterio | Evidencia en este servicio |
|---|---|
| IE1 e IE2 | Rutas REST en `ControladorInventario` y separación entre controlador, servicio, repositorios y entidades. |
| IE3 | Solicitudes correctas y errores `400`, `403`, `404` y `409` en Postman. |
| IE4 e IE6 | H2, Flyway y JPA; relaciones de existencias con medicamento y sucursal. |
| IE5 | CRUD completo de un medicamento temporal y consultas de sus filas en H2. |
| IE7 e IE8 | `pom.xml`, Maven Wrapper, pruebas y JAR ejecutable. |
| IE9 | Ramas `main`, `develop` y `feature/inventario-service` en el repositorio actual. |
| IE10 | Clonación, configuración, compilación y ejecución reproducibles. |

## Requisitos y obtención del código

- JDK 21, Git y acceso a Maven Central para descargar dependencias la primera vez.
- Puerto `8080` libre. H2 viene incluido; no se instala un servidor de base de datos.
- Para escribir, Auth debe estar iniciado en `http://localhost:8081` y debe existir un usuario local con rol `FARMACEUTICO`.
- En Windows usar PowerShell; en macOS y Linux usar Bash. Maven Wrapper evita instalar Maven aparte.

Este repositorio es independiente y **todavía no tiene remoto de GitHub**. Para probar la clonación desde su raíz local, usar una carpeta de destino vacía. Al publicarlo, sustituir `.` por la URL real del nuevo repositorio.

### Windows

```powershell
git clone . ..\inventario-copia
Set-Location ..\inventario-copia
git switch develop
java -version
```

### macOS y Linux

```bash
git clone . ../inventario-copia
cd ../inventario-copia
git switch develop
java -version
```

Todos los comandos siguientes se ejecutan desde la raíz del repositorio de Inventario, donde están `pom.xml` y Maven Wrapper.

## Compilar, probar y empaquetar

Ejecutar desde la carpeta que contiene este README y `pom.xml`. Detener el JAR si está corriendo antes de `clean`, especialmente en Windows.

### Windows

```powershell
.\mvnw.cmd clean verify
Get-Item .\target\inventario-0.0.1-SNAPSHOT.jar
```

### macOS y Linux

```bash
bash ./mvnw clean verify
ls -lh target/inventario-0.0.1-SNAPSHOT.jar
```

`verify` compila, ejecuta pruebas y empaqueta. Para mostrar la fase `package` de Maven en el video también puede usarse `clean package`. Comprobar `BUILD SUCCESS` y el JAR antes de arrancarlo. El `pom.xml` declara Spring Boot 4.1.1, Java 21, Web MVC, Security, servidor de recursos OAuth2, JPA, Validation, Flyway, H2, Actuator, cliente SQS y dependencias de prueba.

## Configurar y ejecutar localmente

Auth e Inventario deben usar **el mismo** `RECETAYA_JWT_EMISOR` y `RECETAYA_JWT_SECRETO`. El secreto debe ser aleatorio y tener al menos 32 caracteres UTF-8; generarlo fuera de cámara y no guardarlo en Git. Para la demostración con H2 local, mantener SQS deshabilitado.

El README de Auth incluye comandos para generar un secreto local. Generarlo una sola vez y copiar el mismo valor a ambas terminales; no generar otro secreto independiente para Inventario.

### Windows: en la terminal de Inventario

```powershell
$env:RECETAYA_JWT_EMISOR = 'http://localhost:8081'
$env:RECETAYA_JWT_SECRETO = Read-Host 'El mismo secreto JWT usado en Auth'
$env:RECETAYA_SQS_HABILITADA = 'false'
java -jar .\target\inventario-0.0.1-SNAPSHOT.jar --spring.profiles.active=desarrollo
```

### macOS y Linux: en la terminal de Inventario

```bash
export RECETAYA_JWT_EMISOR='http://localhost:8081'
read -r -s -p 'El mismo secreto JWT usado en Auth: ' RECETAYA_JWT_SECRETO; printf '\n'
export RECETAYA_JWT_SECRETO
export RECETAYA_SQS_HABILITADA=false
java -jar target/inventario-0.0.1-SNAPSHOT.jar --spring.profiles.active=desarrollo
```

Ejecutar desde esta carpeta, porque `jdbc:h2:file:./data/inventario-recetaya` es relativa al directorio actual. El perfil `desarrollo` usa H2 de archivo, habilita la consola y deja las lecturas GET públicas; las escrituras requieren JWT con rol `FARMACEUTICO`.

Comprobar `GET http://localhost:8080/actuator/health`: debe responder `200` y `status: UP`. En Windows puede usarse `Invoke-RestMethod http://localhost:8080/actuator/health`; en macOS y Linux, `curl -fsS http://localhost:8080/actuator/health`.

## Obtener el token en Auth

Iniciar sesión desde Postman con `POST http://localhost:8081/api/v1/autenticacion/iniciar-sesion`, usando el correo y la contraseña **locales** del farmacéutico configurado en Auth:

```json
{
  "correoElectronico": "farmaceutico@local.test",
  "contrasena": "<contraseña local>"
}
```

La respuesta `200` incluye `tokenAcceso`. En las solicitudes de escritura de Inventario usar `Authorization: Bearer <tokenAcceso>`. No mostrar ni exportar el token o la contraseña en el video.

## Rutas REST principales

| Método | Ruta | Resultado esperado |
|---|---|---|
| `GET` | `/api/v1/inventario/medicamentos` | `200`, lista de medicamentos. |
| `POST` | `/api/v1/inventario/medicamentos` | `201`, medicamento creado con `id`. |
| `GET` | `/api/v1/inventario/medicamentos/{id}` | `200` o `404`. |
| `PUT` | `/api/v1/inventario/medicamentos/{id}` | `200`, medicamento actualizado. |
| `DELETE` | `/api/v1/inventario/medicamentos/{id}` | `204`; puede dar `409` si tiene existencias o historial de reservas. |
| `GET` / `POST` / `PUT` / `DELETE` | `/api/v1/inventario/sucursales` y `/{id}` | Lista, crea, actualiza o elimina sucursales. |
| `GET` / `PUT` | `/api/v1/inventario/sucursales/{id}/existencias/{medicamentoId}` | Consulta o establece la cantidad física. |

Los `POST`, `PUT` y `DELETE` requieren el rol `FARMACEUTICO`. Las lecturas GET son públicas en el perfil `desarrollo`. El cuerpo para establecer existencias es `{"cantidadFisica":25}`.

## Demostración CRUD y persistencia (IE3, IE4 e IE5)

Usar un medicamento **temporal sin existencias**; no usar el medicamento de una receta. Cambiar el código en cada repetición, por ejemplo `VIDEO-20261028-01`.

1. En Postman, enviar `POST http://localhost:8080/api/v1/inventario/medicamentos` con JWT farmacéutico:

   ```json
   {"codigo":"VIDEO-20261028-01","nombre":"Medicamento de demostración","presentacion":"Caja"}
   ```

   Mostrar `201` y copiar el `id` devuelto.
2. Enviar `GET /api/v1/inventario/medicamentos/{id}`. Mostrar `200` y los mismos datos.
3. Enviar `PUT /api/v1/inventario/medicamentos/{id}` con el **mismo código** y el nombre `Medicamento actualizado`. Mostrar `200`.
4. Enviar `DELETE /api/v1/inventario/medicamentos/{id}`. Mostrar `204` sin cuerpo.
5. Repetir `GET` por `id`. Mostrar `404` y el mensaje `Medicamento no encontrado.`

La consola H2 del perfil `desarrollo` está en `http://localhost:8080/consola-h2`. Usar la URL, usuario y contraseña de la configuración local, sin incluirlos en capturas. Para comprobar cada cambio:

```sql
SELECT codigo, nombre FROM medicamento WHERE codigo = 'VIDEO-20261028-01';
```

La consulta debe mostrar una fila tras el `POST`, el nombre nuevo tras el `PUT` y ninguna fila tras el `DELETE`. No abrir directamente el archivo `.mv.db` mientras el servicio lo utiliza.

Mostrar también errores controlados: código vacío (`400`), escritura con JWT de médico (`403`), recurso eliminado (`404`) y código duplicado (`409`). En las respuestas de la API observar `codigoEstado`, `mensaje` y `ruta` cuando se entreguen.

## Base de datos y estructura

- `src/main/resources/application.yaml`: perfil predeterminado `desarrollo`, configuración JPA/Flyway, JWT y SQS.
- `src/main/resources/application-desarrollo.yaml`: H2 de archivo y consola local. No mostrar sus credenciales durante la presentación.
- `src/main/resources/bd/migracion/`: migraciones de catálogo, existencias, reservas y bandeja de salida.
- `entidad/Medicamento.java`, `Sucursal.java`, `ExistenciaSucursal.java` y entidades de reserva: mapeo JPA. `ExistenciaSucursal` une sucursal y medicamento con dos relaciones `@ManyToOne` y clave compuesta.
- `repositorio/`, `servicio/`, `controlador/` y `transferencia/`: acceso a datos, reglas de negocio, rutas y cuerpos JSON.

La reserva asíncrona mediante SQS queda deshabilitada en esta demostración local. No presentar una receta pendiente como reserva confirmada ni una dispensación como entrega completada.

## Ramas y entrega

En este repositorio, `main` representa la base estable, `develop` prepara la integración y `feature/inventario-service` permite continuar el trabajo de Inventario. Las tres ramas locales parten de la extracción del servicio desde el repositorio original. Para IE9, mostrar las ramas y commits descriptivos con `git branch -a` y `git log --oneline`. Cuando se publique, indicar su URL real en el material de entrega.

La evaluación solicita enlace(s) de GitHub y un video de **3 a 8 minutos**. En el video deben escucharse las voces de ambos estudiantes con audio claro; mostrar comandos y resultados ejecutados, respuestas de Postman y filas reales de H2. Entregar los enlaces en AVA y enviar copia al correo del docente según la pauta.
## EP3 en AWS Academy y Docker Swarm

El flujo es Recetas → SQS → Lambda → API Gateway (ruta IAM) → Inventario. Inventario registra en una transacción la decisión sobre las existencias y el resultado pendiente de publicación. La Lambda devuelve éxito solo después del HTTP 204. Si falla la conexión, devuelve el identificador a SQS mediante ReportBatchItemFailures. La solicitud vuelve a estar visible tras 180 segundos y se conserva hasta 14 días. Una reserva rechazada por stock insuficiente sí es una decisión definitiva. Las entregas duplicadas se correlacionan por el identificador original. Recetas y Dispensación reciben sus resultados en colas distintas.

### Preparar el laboratorio

1. En el curso, entra en el laboratorio asignado y pulsa **Start Lab**. Usa la región que indique el laboratorio. Obtén la cuenta y el ARN efectivo con `aws sts get-caller-identity`. Las claves temporales incluyen un token de sesión y caducan. Renuévalas desde AWS Details antes de ejecutar el pipeline.
2. Prepara nodos Linux EC2 **privados** con Docker Engine, salida HTTPS (GitHub, registro de imágenes, servicios AWS) y un perfil de instancia permitido por el laboratorio. El SDK Java usa dicho perfil para enviar a las colas de solicitudes/resultados y recibir y borrar mensajes en las colas de resultados. Habilita IMDSv2 con límite de saltos 2 para contenedores. Permite TCP 2377 y TCP/UDP 7946 y UDP 4789 únicamente entre nodos autorizados. Los puertos 8080–8083 deben aceptar tráfico de aplicaciones exclusivamente desde el grupo del balanceador interno creado por la plantilla. Comprueba todos los grupos asociados al nodo. No abras esos puertos a Internet. MySQL permanece en la red privada de cada stack. El puerto 3306 no se publica.
3. Inicializa el manager y añade nodos desde sus IP privadas. Ejecuta en el manager los comandos siguientes y usa el comando join que corresponda en cada nodo. Trata el token como secreto.
```bash
read -r -p "IP privada del manager: " IP_PRIVADA
export IP_PRIVADA
sh infraestructura/iniciar-swarm.sh
docker swarm join-token manager
docker swarm join-token worker
docker node ls
```
4. Selecciona un único nodo persistente para cada volumen MySQL. Ejecuta en el manager `docker node update --label-add bd_inventario=si NODO` y repite con bd_auth, bd_recetas y bd_dispensacion. Se puede usar el mismo nodo en una demostración pequeña. Escala solo la aplicación. Cada servidor MySQL guarda su esquema en un volumen local y las réplicas se conectan por JDBC. Protege los volúmenes con copias de seguridad. La caída del nodo de datos requiere recuperarlo o restaurar el volumen antes de mover su etiqueta.
5. Crea los secretos en el manager. Usa un JWT compartido y contraseñas distintas para cada usuario de aplicación y cada usuario root de MySQL. Define la contraseña inicial del farmacéutico de forma interactiva.
```bash
for nombre in recetaya_jwt bd_auth bd_recetas bd_inventario bd_dispensacion; do
  openssl rand -hex 32 | tr -d '\n' | docker secret create "$nombre" -
done
read -rs -p "Contraseña inicial del farmacéutico: " clave
printf '%s' "$clave" | docker secret create clave_farmaceutico -
unset clave
```
6. En cada repositorio configura un runner Linux con etiquetas self-hosted, linux y swarm-manager en el manager, con Docker, AWS CLI y AWS SAM CLI. Usa un runner dedicado a repositorios de confianza. Configura el entorno GitHub **nube** con secretos AWS_ACCESS_KEY_ID, AWS_SECRET_ACCESS_KEY y AWS_SESSION_TOKEN, y variables AWS_REGION y CORREO_FARMACEUTICO. Gestiona el acceso al runner y al entorno de despliegue solo desde ramas protegidas.
7. En Inventario configura además VPC, SUBREDES (dos IDs privados de diferentes zonas separados por coma), NODO (ID de instancia del manager) y GRUPO_NODO (grupo de seguridad de la instancia). ROL_LAMBDA es el ARN del rol **existente** autorizado para Lambda en tu laboratorio. Comprueba confianza en lambda.amazonaws.com, escritura de logs, lectura/borrado de la cola de solicitudes, lectura de ClaveReserva en Secrets Manager e invocación execute-api:Invoke sobre POST /interno/reservas. Quien despliega necesita permisos para pasar ese rol y aprovisionar los recursos de la plantilla. Las políticas dependen del curso. Si el rol disponible no admite estas operaciones, solicita al docente el rol habilitado.
8. Ejecuta primero el workflow de Inventario desde main. SAM empaqueta la función y crea el stack recetaya-ep3. Después ejecuta los otros tres workflows desde main. En cada push a develop se comprueba el build y las pruebas. En main se publica la imagen etiquetada por commit en GHCR y se actualiza su stack. El pipeline lee las URL de las colas desde CloudFormation y crea el secreto interno de Swarm a partir del secreto de Lambda. Para recrear toda la pila, sincroniza ese secreto de nuevo.

### Crear la función Java desde la consola de AWS Academy

Desde la raíz del repositorio Inventario, compila y prueba la función con Java 21.

```powershell
mvn -B -f infraestructura/lambda/pom.xml verify
```

En Lambda, selecciona **Java 21**, arquitectura **x86_64** y un rol de ejecución existente autorizado por el laboratorio. Sube `infraestructura/lambda/target/lambda-reservas.zip` y configura el handler `cl.recetaya.inventario.lambda.ProcesarReserva::handleRequest`. Configura un tiempo de espera de 25 segundos.

Define `URL_INVENTARIO` con la URL base de API Gateway seguida de `/interno/reservas` y `SECRETO` con el ARN o el nombre del secreto de Secrets Manager. Inventario debe recibir el mismo valor del secreto mediante `clave_reserva` en Swarm. AWS define `AWS_REGION` en el entorno de la función.

Conecta la cola de solicitudes (por ejemplo, `ReservasQueue`) de la misma región como disparador y configura tamaño de lote 1 y `ReportBatchItemFailures`. Usa 180 segundos de visibilidad en la cola. El handler conserva el cuerpo original del evento de Receta Ya y lo envía por HTTPS con firma SigV4. Solo una respuesta HTTP 204 confirma el procesamiento. Un error de red o cualquier otro código deja el identificador del mensaje en la respuesta de reintento.

El workflow de Inventario genera el mismo ZIP antes de ejecutar `sam deploy`. Para un despliegue manual con SAM, ejecuta primero el comando Maven de arriba y utiliza la plantilla `infraestructura/plantilla.json`. La plantilla aprovisiona sus propias colas y su propia función.

### Evidencias de la evaluación

Obtén la URL pública de API Gateway y úsala como base en Postman sustituyendo host y puerto de los cuatro servicios. Mantén sus rutas /api/v1 y sus tokens JWT. La ruta de reserva interna exige firma AWS IAM y credencial de máquina. Los nodos permanecen privados detrás de VPC Link y NLB.
```bash
aws cloudformation describe-stacks --stack-name recetaya-ep3 --query 'Stacks[0].Outputs'
docker stack services inventario
docker service scale inventario_inventario=2
docker service ps inventario_inventario
docker service scale inventario_inventario=1
```
Para una prueba de caída, prepara un médico, una sucursal y un medicamento con stock. Escala inventario_inventario a cero, crea una receta por API Gateway y conserva su ID. Observa los intentos de Lambda en CloudWatch y los contadores de mensajes visibles y en tránsito de SQS. Recupera una réplica, espera a que expire la visibilidad, consulta la receta y compara las cantidades física y reservada. Verifica que un reintento no duplica la reserva. Repite con cantidad insuficiente para mostrar un rechazo definitivo.

Para el video de 3–8 minutos, David muestra la construcción local, las pruebas del pipeline, los stacks y el escalado. Tomás muestra el recorrido por API Gateway y la prueba de caída y recuperación con la cola y los logs. Graba resultados reales y evita mostrar tokens, secretos y datos personales. Al finalizar la evaluación, retira los stacks Docker y los recursos del laboratorio de acuerdo con las instrucciones del docente.

En Swarm, Connector/J se conecta a MySQL y Flyway ejecuta `src/main/resources/bd/mysql`. El arranque local habitual y las pruebas Maven siguen usando H2. La primera instalación de MySQL crea bases nuevas en `datos_mysql`; los datos existentes en H2 requieren una migración aparte.

### Prueba de MySQL en Docker Desktop

Con las cuatro imágenes construidas con las etiquetas recetaya/auth:ep3, recetaya/inventario:ep3, recetaya/recetas:ep3 y recetaya/dispensacion:ep3, ejecuta desde la carpeta recetaya:

```powershell
foreach ($servicio in 'auth', 'inventario', 'recetas', 'dispensacion') {
    & .\inventario\infraestructura\pruebas\Probar-Contenedor-EP3.ps1 -Servicio $servicio
}
```

El script inicia MySQL y el servicio en una red temporal, ejecuta Flyway y comprueba el estado UP. En Inventario también comprueba la reserva y el conteo de resultados en MySQL al entregar dos veces el mismo evento.
