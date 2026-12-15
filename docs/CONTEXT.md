# CONTEXTO DEL PROYECTO: VNCU (Vincu)

## 1. Resumen del Proyecto

Desarrollo de un MVP tecnológico ("Vincu") que conecta clientes que necesitan servicios para el hogar con técnicos
independientes ("Maestros Obreros").

- **Objetivo/Público:** Presentación universitaria (evaluado por profesores). MVP funcional en 4 sprints de 3 semanas
  (12 semanas total).
- **Modelo de Negocio (MVP):** Clientes publican solicitudes pagando una tarifa -> Técnicos ven lista por categoría e
  indican interés -> Cliente acepta a uno -> Se revela información de contacto y dirección exacta.

## 2. Stack Tecnológico

- **Frontend:** Next.js (App Router, mobile-first responsivo), Tailwind CSS v4, `react-hook-form` para validaciones,
  Axios centralizado (`src/lib/axios.ts`).
- **Backend:** Spring Boot (Java 21), Arquitectura modular (Controller, Service, Repository), DTOs basados en `records`
  de Java, Spring Security (BCryptPasswordEncoder).
- **Base de Datos:** PostgreSQL (Puerto 5433 local). Uso de `UUID` nativo para llaves primarias (extensión `pgcrypto`).
- **Infraestructura:** Despliegue de manera local por el momento.

## 3. Estado Actual del Desarrollo

### Frontend (`../vncu-frontend/src`)

- El frontend organiza el código en `app`, `components`, `lib`, `services` y `types`.
- **Registro (`/register`):** Formulario dinámico por rol (Cliente/Técnico) validado con `react-hook-form`.
  El selector del técnico consulta el catálogo de oficios activos. Redirección automática tras registro.
- **Login (`/login`):** Guarda el JWT (`vncu_token`), el rol (`vncu_role`) y el ID (`vncu_user_id`) en
  `localStorage`. Redirige a `/dashboard/client`, `/dashboard/technician` o `/admin/statistics/users` según el rol.

### Backend & Base de Datos

- **Seguridad (Auth).** CORS permite `http://localhost:3000` por defecto. El login valida las credenciales con
  `BCryptPasswordEncoder` y emite un JWT firmado con HS256 que incluye el ID de usuario y el rol y caduca después
  de 8 horas. Spring Security convierte el rol del JWT en una autoridad `ROLE_*`.
- **Tablas Base (Completadas):** `document_type`, `users`, `client_profiles`, `technician_profiles`. Existen constraints
  `UNIQUE` en documentos para evitar duplicados.
- **Validación de DNI en registro (`ApiPeruDniService`):** Al registrar clientes o técnicos con tipo `DNI`, el backend
  valida existencia del documento y coincidencia de nombres y apellidos (normalizados sin tildes ni distinción de
  mayúsculas/minúsculas) contra `POST https://api.apiperu.pe/dni` usando `APIPERU_TOKEN` (`app.apiperu.token`) y caché en
  memoria de 15 minutos. También expone `POST /api/v1/users/validate-dni` (`permitAll`) para prevalidación en
  `RegisterForm.tsx`. Para `CE` (Carnet de Extranjería) no aplica esta consulta externa.
- **Tablas Geográficas (Completadas):** `ubigeo_departments`, `ubigeo_provinces`, `ubigeo_districts` basadas en el
  estándar del INEI.
- **Data Inicial (Seed):** Insertados los datos geográficos para Lima (15) y Callao (07) con sus respectivas provincias
  y distritos para el funcionamiento del MVP.

## 4. Diseño y Reglas de la Entidad `job_offers` (Publicaciones)

La tabla `job_offers` centraliza el flujo de negocio con las siguientes reglas:

- **Estructura Híbrida de Ubicación:** Almacena `ubigeo_district_id` (para agrupamiento y reportes), `latitude` y
  `longitude` (para búsquedas por radio en kilómetros con la fórmula de Haversine) y `specific_address` (texto plano
  para la calle/número/lote).
- **Regla de Privacidad (Ocultación de Dirección):** El DTO del backend expone las coordenadas al estar el estado en
  `OPEN`, pero envía `specific_address` como `null`. Solo cuando el estado cambia a `IN_PROGRESS` y el usuario que
  consulta es el `technician_id` asignado, se revela la dirección exacta.
- **Relaciones Estrictas:** `client_id` y `technician_id` referencian directamente a las tablas de perfiles
  (`client_profiles` y `technician_profiles`), no a la tabla `users` genérica, evitando asignaciones de roles cruzados.
- **Moneda:** Presupuesto (`max_budget`) almacenado como `DECIMAL(10, 2)`. El símbolo de moneda (S/.) se maneja de forma
  visual y exclusiva en la capa frontend.

## 5. Administración

### Alta manual de administradores

El rol `ADMIN` se asigna mediante un `INSERT` en `users`. El administrador inicia sesión desde el formulario
habitual y su cuenta solo requiere el registro en `users`. El registro público sigue disponible para clientes y
técnicos. El alta administrativa se realiza únicamente desde PostgreSQL.

1. Copiar la sentencia de [create_admin_003.sql](../sql/DML/create_admin_003.sql) al cliente PostgreSQL.
2. Reemplazar el primer `NULL` por el correo y el segundo por la contraseña, ambos entre comillas simples. Usar la
   copia para la ejecución y conservar los `NULL` en el archivo del repositorio.
3. Ejecutar la sentencia para crear la cuenta activa. PostgreSQL genera el hash BCrypt mediante `pgcrypto`, que se
   habilita en [create_users_001.sql](../sql/DDL/create_users_001.sql). La restricción única de `users.email` rechaza
   un correo que ya existe.

### Pantalla de estadísticas

- El menú hamburguesa por rol (VNCU-38), en `src/components/header/header.tsx`, muestra **Estadísticas de usuarios**
  únicamente al rol `ADMIN`. El enlace lleva a `/admin/statistics/users`.
- La pantalla muestra los totales históricos y los nuevos registros del periodo, con los conteos de **Usuarios**
  (`CLIENT`), **MOs** (`TECHNICIAN`) y el total combinado. Se incluyen cuentas activas e inactivas.
- La consulta inicial abarca el día actual y los 27 anteriores. El filtro admite hoy, últimos 7, 28 o 90 días,
  este mes y un rango personalizado. **Aplicar** actualiza los conteos del periodo sin recargar la página.
  **Restablecer** vuelve a los últimos 28 días. El rango aplicado solo afecta los nuevos registros.
- La pantalla gestiona la carga, los errores, la sesión expirada y los periodos sin registros.
  `src/services/statistics.service.ts` envía el JWT en la llamada a la API.

### API y datos

- `GET /api/v1/admin/statistics/users` está protegido por `SecurityConfig`, que exige el rol `ADMIN` para
  `/api/v1/admin/**`. Una petición sin JWT válido recibe `401` y un usuario autenticado con otro rol recibe `403`.
- `startDate` y `endDate` usan el formato `YYYY-MM-DD`. Omitir ambas fechas aplica el periodo predeterminado según
  `America/Lima`. Una fecha faltante, un rango invertido o una fecha futura devuelve `400`. Un rango de un
  solo día es válido.
- El módulo `admin.statistics` consulta `users.role` y `users.created_at` directamente con `JdbcTemplate`.
  El rango de consulta va desde el inicio del primer día hasta antes del inicio del día siguiente a la fecha
  final. La consulta excluye a los administradores y no requiere tablas ni índices nuevos para estadísticas.
- La respuesta incluye el rango aplicado (`startDate`, `endDate`), los totales históricos
  (`totalClients`, `totalTechnicians`, `totalRegistered`) y los del periodo
  (`newClients`, `newTechnicians`, `totalNewRegistered`). Las categorías sin registros devuelven cero.

### Verificación

- `UserStatisticsTest` comprueba el rango por defecto, los conteos, los límites del día y los rangos inválidos.
  `UserStatisticsAccessTest` comprueba el acceso con JWT según el rol. Estas pruebas usan H2.
- Se verificó el alta manual y la generación del hash en PostgreSQL 18. Queda por validar en el entorno real
  el flujo desde el navegador y que `users.created_at`, de tipo `TIMESTAMP` sin zona horaria, use una referencia
  compatible con los límites de fecha de Lima.

### Reclamos sin atender (HU-013)

- El menú hamburguesa incluye **Reclamos** para el rol `ADMIN`. La bandeja en `/admin/complaints` muestra el
  título, la descripción, la fecha y el tipo de cuenta (Usuario o MO). Muestra el nombre del autor cuando existe
  un perfil y permite recorrer los resultados con paginación.
- `GET /api/v1/admin/complaints` exige el rol `ADMIN` y devuelve reclamos de `CLIENT` y `TECHNICIAN` con estado
  `RECEIVED`. Los estados `IN_REVIEW`, `RESOLVED` y `REJECTED` quedan fuera de la bandeja. La pantalla es de consulta.
- El endpoint acepta `page` (desde 0) y `size` (10 por defecto y 50 como máximo). La consulta ordena por fecha de
  creación descendente y usa el ID del reclamo como desempate. Reutiliza la tabla `complaint` y los perfiles
  existentes, sin migraciones SQL.
- La ruta general existente `GET /api/v1/complaints/all` también requiere el rol `ADMIN`. Conserva su filtro por
  estado para los consumidores autorizados.
- `AdminComplaintAccessTest` verifica los permisos de ambos listados y el filtro y la paginación de la bandeja.

### Administración de usuarios (HU-014)

- El menú de `ADMIN` incluye **Administración de usuarios**, que abre `/admin/users`. El listado paginado incluye
  Usuarios (`CLIENT`) y MOs (`TECHNICIAN`) activos e inactivos. Si falta un perfil, el correo identifica la cuenta.
- Cada cuenta tiene un botón **Eliminar**. El diálogo muestra el nombre y el alcance del borrado definitivo.
  **Cancelar** conserva la cuenta. **Aceptar** ejecuta el borrado y actualiza el listado.
- `GET /api/v1/admin/users` y `DELETE /api/v1/admin/users/{id}` requieren `ADMIN`. El borrado da `204` si
  se completa, `404` si la cuenta ya no existe y `403` si el ID corresponde a un administrador.
- PostgreSQL elimina en cascada el perfil, los reclamos y los registros dependientes. Para un Usuario, el borrado
  incluye sus publicaciones, propuestas y reseñas asociadas. Para un MO, se conservan las publicaciones de los
  clientes, se cancelan los trabajos en progreso del MO y se conserva el estado de los trabajos completados.
  Las reseñas que el MO escribió se eliminan antes de que PostgreSQL quite su asignación al trabajo.
- El borrado y el recálculo de las calificaciones afectadas se ejecutan en una sola transacción. Se utilizan
  las claves foráneas del esquema existente. Las peticiones autenticadas también comprueban que la cuenta del
  JWT siga existiendo y habilitada con el mismo rol.
- `AdminUserAccessTest` cubre permisos, paginación y rechazo del JWT tras el borrado. En PostgreSQL 18 se
  comprobaron las cascadas, el recálculo de calificaciones y la reversión ante un fallo. En Chrome se probó el
  flujo de confirmación conectado al backend y a esa base temporal.

### Administración de publicaciones (HU-017)

- El menú de `ADMIN` incluye **Administración de publicaciones** y abre `/admin/jobs`. La lista paginada
  muestra todos los estados de publicación, con el título, el cliente, el estado y la fecha de creación.
- **Eliminar** abre un diálogo que identifica la publicación. **Cancelar** conserva la fila y la página actual.
  **Aceptar** elimina la publicación de forma definitiva y actualiza el listado.
- `GET /api/v1/admin/jobs` y `DELETE /api/v1/admin/jobs/{id}` requieren `ADMIN`. El borrado devuelve `204`
  si se completa y `404` si la publicación ya no existe. La operación de cancelación del cliente conserva
  su comportamiento.
- PostgreSQL elimina las propuestas de diagnóstico y las reseñas por las claves foráneas actuales. El backend
  recalcula las calificaciones de las cuentas afectadas dentro de la misma transacción y conserva las cuentas.
- Se verificaron los permisos y el listado paginado con MockMvc, las cascadas y la reversión ante un fallo de
  calificaciones con PostgreSQL 18, y los botones de confirmación desde Chrome conectado al backend.

### Opiniones y calificaciones (HU-036)

- El menú de `ADMIN` incluye **Opiniones y calificaciones**, que abre `/admin/reviews`. Los usuarios sin sesión
  son redirigidos a `/login` y los roles `CLIENT` o `TECHNICIAN` a `/dashboard/client` o `/dashboard/technician`.
- `GET /api/v1/admin/reviews?target=TECHNICIAN|CLIENT&page=0&size=10` requiere `ADMIN`, devuelve el puntaje promedio
  general (`averageRating`), el total acumulado (`totalReviews`) y el listado paginado ordenado por
  `created_at DESC, id DESC` con autor, evaluado, calificación, comentario, fecha y publicación relacionada.

### Gestión de oficios (HU-029)

- Aplicar [create_specialties_007.sql](../sql/DDL/create_specialties_007.sql) y después
  [insert_specialties_004.sql](../sql/DML/insert_specialties_004.sql) antes de desplegar el backend. Spring
  usa `ddl-auto: none`. El seed conserva los seis códigos originales y convierte los nombres históricos
  reconocidos a su código.
- PostgreSQL guarda el catálogo en `specialties`. El código se asigna al crear el oficio y permanece estable.
  Las columnas `technician_profiles.specialty` y `job_offers.specialty` guardan ese código. El backend valida
  altas de técnicos y publicaciones contra los oficios activos y admite tanto el código como el nombre.
- `GET /api/v1/specialties` devuelve los oficios activos ordenados por nombre. El registro de técnicos,
  la creación de publicaciones y los filtros de ambos paneles cargan ese catálogo.
- `GET` y `POST /api/v1/admin/specialties` listan y crean oficios. `PUT /api/v1/admin/specialties/{id}`
  edita el nombre y permite reactivar un oficio. Los nombres eliminan espacios sobrantes y se comprueban
  sin distinguir mayúsculas. El acceso requiere `ADMIN`.
- `DELETE /api/v1/admin/specialties/{id}` devuelve `DELETED` cuando no hay referencias y `DEACTIVATED`
  cuando hay técnicos o publicaciones vinculados. Los registros históricos mantienen el oficio
  y muestran su nombre actual incluso si está inactivo.
- **Gestión de oficios** abre `/admin/specialties` desde el menú del administrador. La pantalla permite
  crear, editar, reactivar y confirmar el borrado o la desactivación.
- Se verificaron el seed y la conversión de valores históricos en PostgreSQL 18. Las pruebas del backend
  cubren permisos, duplicados, edición, reactivación y borrado. En Chrome se comprobó la pantalla de
  gestión, el selector de registro y los filtros de ambos paneles con el catálogo real.

## 6. Próximos Pasos (Historias de Usuario Agrupadas)

- **VNCU-19 a VNCU-22 (Creación de Oferta):**
    - Crear Entidad `JobOffer` y DTOs en Spring Boot.
    - Desarrollar Endpoint POST `/api/v1/jobs`.
    - Crear formulario en el panel del cliente capturando lat/lng desde el navegador.
- **VNCU-23 y VNCU-24 (Listado y Detalle):** Endpoints GET para ofertas del cliente y detalles específicos.
- **VNCU-9 (Filtro por Radio/Especialidad):** Query nativa en el repositorio para buscar trabajos usando lat/lng del
  técnico limitando el radio.
- **VNCU-11:** Pantalla y lógica para actualizar perfiles de usuario.
