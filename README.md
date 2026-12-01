# GestoPago API

Backend compartido por la web y la aplicación móvil. Permite registrar clientes, consultar productos, pagar servicios y recargas, revisar el historial y administrar una sola sesión por usuario.

## Arquitectura

Java 17 con Spring Boot y Gradle, PostgreSQL para los datos y Redis para la caché. La estructura separa controladores REST, servicios, repositorios JPA y DTO. OpenFeign conecta con GestoPago, JAXB interpreta su catálogo XML y Flyway aplica las migraciones al iniciar.

Se relacionan clientes, domicilios, usuarios, cuentas, productos, pagos y sesiones. Las transacciones e índices únicos protegen su consistencia. Los importes usan `BigDecimal` y columnas `NUMERIC`.

![Relación de clientes, domicilios, usuarios y cuentas](docs/diagrama_er_onboarding_de_clientes_personas_fisicas.png)

## Configuración y ejecución

Se necesitan Java 17 o superior, PostgreSQL 16 y Redis 7 para la caché. El repositorio incluye el wrapper de Gradle. En Windows, los servicios locales se levantan con:

```powershell
docker compose up -d
```

La configuración local se carga desde el `.env` de la raíz. Para la conexión local usa `spring.datasource.url`, `spring.datasource.username` y `spring.datasource.password`. La URL del PostgreSQL incluido es `jdbc:postgresql://localhost:5434/gestopagodb`; Redis se publica en `localhost:6380` y se configura con `spring.data.redis.host` y `spring.data.redis.port`.

En el hosting, la conexión se define con `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `SPRING_DATA_REDIS_HOST`, `SPRING_DATA_REDIS_PORT` y, cuando corresponda, `SPRING_DATA_REDIS_PASSWORD`.

| Variable | Uso |
| --- | --- |
| `GESTOPAGO_JWT_SECRET` | Secreto aleatorio de al menos 32 bytes para firmar los JWT. |
| `GESTOPAGO_TOTP_KEY` | Clave de 32 bytes en Base64 para cifrar los secretos del autenticador. |
| `GESTOPAGO_AUTH_ID_DISTRIBUIDOR` | Identificador asignado por GestoPago. |
| `GESTOPAGO_AUTH_CODIGO_DISPOSITIVO` | Código de dispositivo del proveedor. |
| `GESTOPAGO_AUTH_PASSWORD` | Contraseña de integración con el proveedor. |
| `GESTOPAGO_PAGO_SECRET_KEY` | Clave de pagos de 32 bytes en Base64. |
| `GESTOPAGO_PAGO_IV` | Vector de pagos de 16 bytes en Base64. |
| `GESTOPAGO_PAGO_API_KEY` | Clave de acceso al servicio de pagos. |
| `GESTOPAGO_BASE_URL` | Dirección del proveedor; por defecto, `https://gestopago.portalventas.net`. |
| `GESTOPAGO_JWT_EXPIRATION_MINUTES` | Vigencia del acceso; por defecto, 10 minutos. |
| `GESTOPAGO_PRODUCT_CACHE_TTL` | Vigencia de la caché de productos; por defecto, `10m`. |
| `SPRING_MAIL_USERNAME` y `SPRING_MAIL_PASSWORD` | Gmail y contraseña de aplicación para el segundo factor por correo. |
| `PORT` | Puerto de la API; por defecto, `8080`. |

Las claves de JWT y TOTP se generan por separado. Las credenciales y claves de pagos las proporciona GestoPago. El `.env` y las credenciales locales están excluidos de Git y del JAR de entrega.

```powershell
.\gradlew.bat bootRun
```

La dirección local es `http://localhost:8080`. Swagger UI (`/swagger-ui.html`) incluye los modelos completos de solicitudes y respuestas. El estado del servicio se consulta en `/actuator/health`. CORS permite `http://localhost:5173` por defecto; otro origen local se configura con `gestopago.web.allowed-origins` en el `.env`.

### Producción

Activa `SPRING_PROFILES_ACTIVE=prod` y configura:

| Variable | Valor esperado |
| --- | --- |
| `GESTOPAGO_WEB_ALLOWED_ORIGINS` | Origen HTTPS de la web, sin rutas ni barra final. Admite varios orígenes separados por coma. |
| `GESTOPAGO_TRUSTED_PROXIES` | IP o rangos CIDR de los proxies del hosting, separados por coma. |
| `GESTOPAGO_RAILWAY_EDGE` | `true` cuando la API se publica por el proxy HTTP de Railway; `false` por defecto. |
| `GESTOPAGO_WEB_SESION_SAME_SITE` | Política de cookies: `Lax` por defecto; también admite `Strict` o `None`. |

El perfil de producción exige HTTPS, mantiene las cookies `Secure` y `HttpOnly` y deshabilita Swagger. Con proxies propios, las cabeceras `X-Forwarded-For` y `X-Forwarded-Proto` solo se aceptan desde las direcciones configuradas.

En Railway, activa `GESTOPAGO_RAILWAY_EDGE=true` para reconocer el HTTPS mediante `X-Forwarded-Proto` y contar las solicitudes por la IP de `X-Real-IP`. Estas cabeceras las establece su proxy HTTP público. La API debe exponerse mediante ese proxy, sin acceso TCP público, y compartir el entorno únicamente con servicios de confianza: las llamadas por la red privada no pasan por la limpieza de cabeceras del proxy. No se necesitan rangos inventados en `GESTOPAGO_TRUSTED_PROXIES`. [Red pública de Railway](https://docs.railway.com/networking/public-networking/specs-and-limits).

Para usar cookies bajo el mismo dominio, la web puede acceder a la API mediante una ruta `/api` atendida por el proxy del hosting.

Al cambiar variables del servidor, reinicia la API. La URL utilizada por Flutter se configura al compilar su web o APK; es independiente del origen permitido por CORS.

```powershell
.\gradlew.bat bootJar
java -jar build/libs/prueba-1.0.jar
```

## Autenticación y sesión única

La web y el móvil usan el mismo correo y contraseña. El flujo principal utiliza Google Authenticator: el primer acceso devuelve una clave y una URI para presentar el QR o realizar la vinculación manual. El usuario confirma con el código temporal de seis dígitos. Los siguientes accesos solicitan el código del autenticador ya vinculado.

El JWT se emite después de validar el segundo factor en el servidor. Dura 10 minutos por defecto; el refresh token permite renovarlo dentro de una sesión de siete días. Cada renovación cambia el refresh token y su reutilización invalida la sesión.

Si ya existe una sesión activa, la API responde `409` con `confirmacion`, `expiraEn` y `plataformaActiva`. El usuario puede cancelar el cambio o confirmar el cierre de la sesión anterior. La confirmación dura dos minutos y se utiliza una sola vez. Al reemplazar o cerrar una sesión, sus tokens dejan de permitir el acceso. `GET /auth/sesion` permite comprobarlo también mientras la aplicación está visible.

| Método | Endpoint | Solicitud y resultado |
| --- | --- | --- |
| POST | `/auth/totp/login` | `correo` y `contrasena`; devuelve `idVerificacion`, vencimiento y datos de vinculación cuando corresponda. |
| POST | `/auth/2fa/verificar` | `idVerificacion`, `codigo` y `plataforma` (`WEB` o `MOVIL`); devuelve el acceso o el conflicto de sesión. |
| POST | `/auth/sesion/reemplazar` | `confirmacion`; cierra la sesión anterior y abre la nueva. |
| POST | `/auth/sesion/cancelar-reemplazo` | `confirmacion`; conserva la sesión anterior. |
| GET | `/auth/sesion` | JWT; devuelve `datos.activa`. |
| POST | `/auth/refresh` | Móvil: `refreshToken` en JSON. Web: cookie de renovación. |
| POST | `/auth/logout` | JWT; revoca la sesión y elimina la cookie de renovación. |
| GET | `/auth/csrf` | Devuelve `datos.token` y la cookie de protección CSRF. |
| POST | `/auth/login` | `correo` y `contrasena`; inicia el segundo factor por correo usando SMTP. |
| POST | `/auth/2fa/reenviar` | `idVerificacion`; reenvía el código por correo respetando el tiempo de espera. |

Las rutas protegidas reciben `Authorization: Bearer <token>`. El registro, el inicio y la verificación del segundo factor, las confirmaciones de cambio de sesión, la renovación, CSRF y los catálogos de registro permiten acceso sin JWT, con las validaciones propias de cada operación.

En la web se envía `X-GestoPago-Client: WEB` y se habilita el envío de credenciales del navegador. Antes de una operación que cambie datos se obtiene el token en `/auth/csrf` y se envía como `X-CSRF-TOKEN`. La respuesta de acceso web incluye `token`, `expiraEn`, `refreshExpiraEn` y `renovacionPorCookie: true`; el refresh token queda en la cookie y no aparece en el JSON. En móvil sí se entrega `refreshToken` para la renovación.

## Clientes y cuentas

El registro crea al cliente, su domicilio, usuario y cuenta en una sola transacción. La cuenta se genera con un número único de 20 dígitos, queda activa y recibe **$100.00 de saldo inicial para la demostración**. La respuesta contiene `clienteId`, `numeroCuenta` y `saldoInicial`.

Se validan mayoría de edad, nombres de 2 a 50 caracteres, CURP de 18 caracteres, RFC de 13, correo Gmail, teléfonos de 10 dígitos, código postal de cinco dígitos para México e ingreso mayor que cero. CURP, RFC y correo no se repiten. La contraseña tiene exactamente 8 caracteres e incluye mayúscula, minúscula, número y símbolo. La contraseña y el PIN se guardan como hashes BCrypt.

Ejemplo de registro con datos de muestra:

```json
{
  "nombre": "Mariana",
  "apellidoPaterno": "Lopez",
  "apellidoMaterno": "Hernandez",
  "fechaNacimiento": "1998-11-15",
  "curp": "LOHM981115MDFPRR01",
  "rfc": "LOHM981115AB1",
  "correo": "cliente.prueba@gmail.com",
  "contrasena": "Br7!pL2x",
  "verificacionCorreo": "11111111-2222-4333-8444-555555555555",
  "telefonoMovil": "5512345678",
  "sexo": "MUJER",
  "nacionalidad": "Mexicana",
  "estadoCivil": "Soltero",
  "ocupacion": "Profesor",
  "empresa": "Escuela",
  "ingresoMensual": 12000.00,
  "domicilio": {
    "calle": "Hidalgo",
    "numeroExterior": "24",
    "colonia": "Centro",
    "municipio": "Dolores Hidalgo Cuna de la Independencia Nacional",
    "estado": "Guanajuato",
    "codigoPostal": "37800",
    "pais": "México"
  }
}
```

`segundoNombre`, `telefonoAlternativo` y `domicilio.numeroInterior` son opcionales. En una actualización parcial, omitirlos conserva su valor y enviarlos como `null` los limpia. CURP, RFC y número de cuenta no se modifican desde las actualizaciones del cliente.

| Método | Endpoint | Solicitud y resultado |
| --- | --- | --- |
| POST | `/clientes` | Datos del registro; crea cliente, usuario, domicilio y cuenta. |
| POST | `/clientes/registro/correo/solicitar` | Correo Gmail; envía un código de seis dígitos por Brevo y devuelve el identificador de verificación. Vence en cinco minutos; reenvío después de un minuto. |
| POST | `/clientes/registro/correo/confirmar` | `idVerificacion` y `codigo`; confirma el correo durante treinta minutos, con un máximo de cinco intentos. El registro consume la verificación una sola vez. |
| POST | `/clientes/registro/disponibilidad` | Consulta pública con `campo` (`correo`, `curp` o `rfc`) y `valor`; devuelve `datos.disponible`, con límite de 30 consultas por minuto e IP. |
| POST | `/clientes/buscar` | Filtros opcionales por `id`, `curp`, `rfc`, `correo`, `numeroCuenta`, `activa`, `desde`, `hasta`, además de `pagina`, `tamanio`, `parcial` y `detalle`. Solo consulta al cliente autenticado. |
| PUT | `/clientes` | `id` y datos editables completos del cliente y domicilio. |
| PATCH | `/clientes` | `id` y los campos editables que se desean cambiar. |
| POST | `/clientes/desactivar` | `id`; desactiva al cliente, usuario y cuentas conservando sus registros. |
| POST | `/usuarios/consultar` | `id` del usuario; devuelve su perfil y `clienteId`. |
| PUT | `/usuarios/password` | `contrasenaActual` y `contrasenaNueva`; comprueba la actual y exige una nueva diferente. |
| GET | `/cuentas/propias` | Lista las cuentas activas con `idCuenta` y `ultimosDigitos`. |
| GET | `/cuentas/propias/gestion` | Lista las cuentas propias con `idCuenta`, `ultimosDigitos`, `saldo` y `estatus`. |
| POST | `/cuentas/buscar` | `numeroCuenta`, `soloActivas`, `pagina` y `tamanio`, opcionales; devuelve número, saldo y estatus de las cuentas propias. |
| POST | `/cuentas/desactivar` | `idCuenta`; desactiva una cuenta propia que cumpla las condiciones de saldo. |
| POST | `/cuentas/cancelar` | `numeroCuenta`; cancela una cuenta propia sin saldo ni retenciones. |

Las consultas y cambios comprueban la propiedad desde la sesión. La desactivación conserva el historial; no hay reactivación desde la aplicación de clientes.

## Catálogos de registro y productos

Países, nacionalidades y ocupaciones se consultan en las tablas `gestopago_catalogo_paises`, `gestopago_catalogo_nacionalidades` y `gestopago_catalogo_ocupaciones`. La migración V25 carga 250 países, 72 nacionalidades y 100 profesiones y oficios. Sus fuentes están en [fuentes.json](src/main/resources/catalogos/fuentes.json). Los nombres de ocupaciones se toman de la primera página del PDF de profesiones; se conservan completos cuando hace falta y no se incluye Desempleado. Los domicilios de México se consultan en PostgreSQL, en `gestopago_codigos_postales`. La migración V21 crea la tabla y carga 158,570 combinaciones únicas de código postal, estado, municipio y colonia a partir de CPdescarga.txt de Correos de México. El índice único comienza por código postal para facilitar su búsqueda. No requiere credenciales ni conexión con un proveedor postal externo.

| Método | Endpoint | Parámetros |
| --- | --- | --- |
| GET | `/catalogos/codigos-postales/{codigoPostal}` | Código postal mexicano de cinco dígitos; devuelve país, estado, municipio y colonias con ciudad cuando está disponible. |
| GET | `/catalogos/paises` | Países almacenados en el catálogo; admite `busqueda`. |
| GET | `/catalogos/nacionalidades` | `busqueda`, opcional. |
| GET | `/catalogos/ocupaciones` | `busqueda`, opcional. |
| GET | `/gestopago/productos` | JWT; devuelve el catálogo disponible. |
| POST | `/gestopago/productos/paginar` | JWT y `{"pagina":0,"tamanio":10}`. |

Nacionalidades y ocupaciones devuelven listas en `datos`, con identificadores y nombres. La consulta postal devuelve un objeto con `codigoPostal`, `pais`, `estado`, `municipio` y `colonias`; cada colonia contiene `nombre` y `ciudad`. Los productos incluyen `idServicio`, `idProducto`, `idCatTipoServicio`, `servicio`, `producto`, `tipoFront`, `precio`, `tipoReferencia`, `leyenda`, `showAyuda` y `hasDigitoVerificador`. `tipoFront = 1` identifica recargas de importe fijo y `tipoFront = 2`, servicios de importe capturado.

El catálogo de productos se sincroniza con GestoPago cada día a las 12:00, hora de Ciudad de México, y utiliza caché Redis. La sincronización actualiza productos y desactiva los que salen del catálogo sin borrar sus operaciones. Se evita reemplazar los datos con respuestas vacías o incompletas. El acceso HTTP a `/gestopago/productos/sincronizar` y a las rutas de `/personas` está bloqueado para los clientes.

## Comprobantes por correo

Cada pago que termina como exitoso o fallido guarda un comprobante para enviarlo al correo del usuario asociado a la cuenta. Incluye servicio, producto, importe, UPC, fecha y los últimos cuatro dígitos de la cuenta. Los fallidos incluyen el motivo y el mensaje de GestoPago cuando están disponibles. Los pendientes esperan su resolución.

El envío utiliza la API HTTPS de Brevo. Se configura con `BREVO_API_KEY`, `BREVO_SENDER_EMAIL` y `BREVO_SENDER_NAME` en el `.env` local o en las variables de Railway. El remitente debe estar verificado en Brevo. La migración V22 crea `gestopago_comprobantes_correo`; no se envían pagos anteriores a esta integración.

La cola se procesa cada 15 segundos y conserva los comprobantes después de reiniciar la API. Cada pago tiene un único registro y una clave de idempotencia de Brevo. Los errores temporales se reintentan hasta cinco veces, separados por un minuto. Los errores definitivos y los intentos antiguos con resultado incierto se conservan para revisión; el correo no modifica el resultado del pago. La aceptación por Brevo se registra junto con su identificador de mensaje.

## Pagos e historial

Para iniciar un pago se envían los identificadores y el precio del catálogo vigente, la referencia del servicio, el PIN y una cuenta propia activa. Se utiliza `idCuenta` o `numeroCuenta`, nunca ambos. Con `idCuenta`, la respuesta oculta el número completo y entrega sus últimos cuatro dígitos.

```json
{
  "idCuenta": 7,
  "idServicio": 1,
  "idProducto": 123,
  "tipoFront": 1,
  "montoPago": 100.00,
  "referencia": "5512345678",
  "pin": "483927"
}
```

Los identificadores del ejemplo se sustituyen por los obtenidos del catálogo. La API comprueba producto, servicio, tipo de operación, referencia, importe, PIN, propiedad y saldo disponible. Cinco fallos de PIN bloquean su uso durante 15 minutos.

| Método | Endpoint | Solicitud y resultado |
| --- | --- | --- |
| POST | `/pagos` | Datos del pago; devuelve UPC, importe, estado y datos de la operación. |
| POST | `/pagos/consultar` | `upc` y, opcionalmente, `ocultarNumeroCuenta: true`; consulta y actualiza el estado del pago propio. |
| POST | `/pagos/historial` | `{"pagina":0,"tamanio":10}`; lista los pagos propios del más reciente al más antiguo. |

El historial incluye pagos `EXITOSO`, `PENDIENTE` y `FALLIDO`, con `upc`, `producto`, `monto`, `fecha`, `fechaCreacion`, `estatus` y `tipoFront`. El detalle añade autorización, terminación de la cuenta y, cuando existen, `codigoProveedor`, `mensajeProveedor`, `detalleComunicacion` y `codigoHttpProveedor`. La interfaz muestra el motivo y el mensaje de GestoPago cuando el pago es fallido.

Antes del envío se genera un UPC único y se retiene el importe bajo bloqueo de la cuenta. Las solicitudes se cifran según el contrato del proveedor. Solo se descuenta el saldo cuando GestoPago confirma el éxito y solo se libera la retención ante un rechazo confirmado. Una respuesta incierta conserva el estado pendiente y se consulta con `confirmTx`; no se repite el envío inicial. Los casos sin resolución durante 24 horas se identifican con `requiereRevisionManual` y conservan su retención.

La integración utiliza `/sistema/app/jwt-gp/authenticate/`, `/sistema/service/getProductList.do`, `/sistema/service/sendTx.do` y `/sistema/service/confirmTx.do`. El token del proveedor se guarda y reutiliza. Las operaciones se envían al servicio real: un HTTP `200` de la API no convierte por sí mismo un pago en exitoso; el resultado se determina con `estatus` y la confirmación del proveedor.

## Respuestas y errores

Las solicitudes con cuerpo usan `Content-Type: application/json`. La mayoría de las respuestas sigue este formato:

```json
{
  "codigo": 0,
  "mensaje": "Cuentas propias consultadas",
  "datos": [
    {"idCuenta": 7, "ultimosDigitos": "0724", "saldo": 500.00, "estatus": "ACTIVA"}
  ]
}
```

Los errores usan `codigo: 1` y un `mensaje` comprensible. Las validaciones añaden `errores` por campo; algunos errores de seguridad incluyen `motivo`. La creación y consulta individual de pagos devuelven directamente el objeto del pago.

Las páginas empiezan en `0`, admiten `tamanio` de `1` a `100` y usan `20` por defecto. Las respuestas paginadas contienen `content` y `page`; la búsqueda de clientes los incluye dentro de `datos.resultados`. Las fechas de operaciones se entregan en UTC.

| HTTP | Significado |
| --- | --- |
| `200` / `201` | Solicitud atendida / cliente creado. |
| `400` | Datos o JSON inválidos. |
| `401` / `403` | Credenciales o sesión inválidas / acceso denegado o protección CSRF inválida. |
| `404` / `405` | Recurso inexistente / método no permitido. |
| `409` | Duplicados, conflicto de sesión o una condición de negocio que impide la operación. |
| `413` | Cuerpo JSON mayor de 32 KB. |
| `429` | Límite de solicitudes o intentos alcanzado. |
| `500` / `502` / `503` | Error interno, resultado de comunicación indeterminado o servicio no disponible. |

## Seguridad y límites

Los controles se aplican en la API sin roles: cada usuario opera sobre sus propios datos. Los secretos TOTP se cifran, los refresh tokens se guardan mediante su huella y las sesiones se verifican en el servidor. Los errores no muestran trazas y los eventos de seguridad se registran sin contraseñas, PIN, códigos temporales ni tokens.

| Control | Límite |
| --- | --- |
| General por IP | 180 solicitudes por minuto. |
| General por usuario autenticado | 120 solicitudes por minuto. |
| Inicio de sesión por IP | 15 solicitudes por minuto. |
| Inicio de sesión por cuenta | 10 intentos cada 5 minutos. |
| Registro por IP | 5 solicitudes por minuto. |
| Verificación y reenvío por IP | 30 solicitudes por minuto. |
| Sesiones, consulta de estado de pago y operaciones sensibles por grupo e IP | 30 solicitudes por minuto. |
| Pagos y otros cambios sensibles por usuario | 10 solicitudes por minuto, compartidas entre esas operaciones. |

Los contadores se guardan en PostgreSQL y se comparten entre instancias. Las respuestas del limitador incluyen `Retry-After` en segundos. El autenticador aplica además su bloqueo de cinco fallos durante 10 minutos; el PIN mantiene su bloqueo independiente.

## Pruebas

```powershell
.\gradlew.bat test
```

Se prueban registro, validaciones, catálogos, consultas propias, pagos, historial, autenticación, cookies, CSRF, sesión única y límites de solicitudes. Las pruebas de integración utilizan una base PostgreSQL de pruebas configurada con `GESTOPAGO_TEST_DB_URL`, `GESTOPAGO_TEST_DB_USER` y `GESTOPAGO_TEST_DB_PASSWORD`. Cubren solicitudes simultáneas, límites compartidos y descuentos de saldo realizados una sola vez. Sin esas variables, se ejecutan las pruebas que no necesitan esa base externa.

El código aceptado por Google Authenticator al iniciar sesión se guarda como hash BCrypt asociado a esa sesión y se utiliza como PIN de compras. Se conserva al renovar el acceso y deja de funcionar al cerrar o sustituir la sesión. El registro ya no solicita un PIN fijo.

Los productos con `tipoReferencia` `a` o `ab` requieren un teléfono de diez dígitos. Los demás conservan su referencia de servicio. Al reservar un pago se guarda la leyenda del producto; se devuelve en la consulta y se incluye en el comprobante por correo.

Los domicilios de otros países admiten captura manual de estado, municipio y colonia, con letras, números y espacios. Su código postal admite hasta 20 caracteres, con letras, números, espacios y guion. México conserva el código postal de cinco dígitos y la consulta de su catálogo postal.
