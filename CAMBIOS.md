# Registro de cambios – CitaFácil

Todas las rutas son relativas a `app/src/main/`.

## 1. Horarios
**Archivos:** `java/com/example/ui/viewmodel/AppointmentViewModel.kt`, `java/com/example/ui/components/DateTimePickerDialogs.kt`, `java/com/example/ui/screens/AppointmentFormScreen.kt`, `java/com/example/data/model/Appointment.kt`

- **Sin choques de horario:** dos citas activas ya no pueden ocupar el mismo horario. Se toma en cuenta la duración total (servicio + complementos). Las citas canceladas no bloquean el horario.
- **Sin horas pasadas:** no se puede elegir la hora actual ni una anterior. Al editar una cita que ya pasó, sí se puede guardar si no se mueve de su fecha y hora originales.
- **DatePicker:** los días anteriores a hoy aparecen deshabilitados (`SelectableDates`).
- **TimePicker:** muestra el error en vivo y no deja confirmar un horario inválido.
- **Formulario:** muestra el error de horario y la lista de horarios ocupados ese día.
- **Bug extra corregido:** el DatePicker devuelve la fecha en UTC, y en México (UTC‑6) se guardaba el día anterior. Ahora se convierte a la fecha local.
- Funciones nuevas: `validateSchedule()`, `occupiedSlotsFor()`, `utcDateToLocalMidnight()`, `localDateToUtcMidnight()`, `formatTime()`, `Appointment.getStartMillis()`, `Appointment.getEndMillis()`, `combineDateAndTime()`.

## 2. Teléfono (exactamente 10 números)
**Archivos:** `AppointmentViewModel.kt` (`updateFormClientPhone`, `saveAppointment`), `AppointmentFormScreen.kt`

- Solo acepta dígitos y como máximo 10 (lo demás se descarta al escribir).
- Teclado numérico y contador `x/10 dígitos`.
- Al guardar exige exactamente 10 (antes bastaban 7).
- El teléfono del negocio en Ajustes también quedó limitado a 10 dígitos.

## 3. Correo
**Archivos:** `AppointmentViewModel.kt` (`updateFormClientEmail`, `isValidEmail`, `saveAppointment`), `AppointmentFormScreen.kt`

- Debe tener `usuario@dominio.ext` (con `@`, un punto en el dominio y una extensión de al menos 2 letras).
- El error se muestra en vivo y bloquea el guardado. Se quitan los espacios.
- El campo sigue siendo **opcional**: vacío es válido, pero si se escribe debe ser correcto.

## 4. Permisos al ingresar
**Archivos nuevos:** `java/com/example/ui/components/AppPermissions.kt`, `java/com/example/data/local/AppPreferences.kt`
**Modificados:** `MainActivity.kt`, `AndroidManifest.xml`, `SettingsScreen.kt`

- Al abrir la app aparece un diálogo con tres opciones:
  - **Permitir en todo momento:** pide el permiso al sistema y guarda la elección. Solo se vuelve a preguntar si se quita el permiso desde Ajustes.
  - **Permitir solo una vez:** pide el permiso solo para esta sesión; se vuelve a preguntar la próxima vez.
  - **Nunca:** guarda la elección y muestra el diálogo "Permisos desactivados" con el botón **Ir a Ajustes**, que abre los permisos de la app en el sistema. El aviso se repite al abrir la app mientras sigan desactivados.
- Si Android bloquea el permiso (se negó varias veces), también se manda a Ajustes.
- Al volver de Ajustes la app revisa sola si ya se activaron.
- En Configuración hay una nueva tarjeta **Permisos** con el estado actual y el botón "Administrar permisos en Ajustes".
- Permiso declarado: `POST_NOTIFICATIONS` (Android 13+). Para agregar más permisos, añádelos a `requiredRuntimePermissions()` y al Manifest.

## 5. Nombre de la empresa
**Archivos:** `AppPreferences.kt` (nuevo), `AppointmentViewModel.kt`, `SettingsScreen.kt`, `AppointmentsListScreen.kt`

- **Problema:** el nombre estaba en un `remember { mutableStateOf(...) }` dentro de Ajustes, así que volvía solo al valor original cada vez que se salía de la pantalla, y nunca se usaba (los mensajes decían siempre "CitaFácil").
- **Solución:** el nombre se guarda en `SharedPreferences` y lo expone el ViewModel (`businessName`, `updateBusinessName`).
- Aparece en el encabezado de la lista de citas y en los mensajes de WhatsApp, SMS y correo.

---

# Segunda entrega – Roles (Usuario, Cliente, Administrador) y cuentas

## 6. Roles

| Rol | Quién es | Qué puede hacer |
|---|---|---|
| **Usuario** | La persona que quiere una cita | Crear su cuenta; ver la lista de negocios; elegir un día y un servicio y revisar qué horarios están disponibles, ocupados o ya pasaron; solicitar una cita (queda *Pendiente*); ver y cancelar sus solicitudes pendientes en "Mis citas". No ve los datos de otras personas: solo ve "Ocupado". |
| **Cliente** | El negocio (dueño o encargado) | Todo lo que ya hacía la app: recibir las citas (incluidas las que piden los Usuarios), cambiar su estado, editarlas, notificar por WhatsApp/SMS/correo y editar los datos del negocio. Ahora solo ve las citas de **su** negocio. |
| **Administrador** | Quien gestiona la plataforma | Crear negocios nuevos junto con la cuenta de su dueño (Cliente); editar nombre, descripción, dirección, teléfono y horario de atención; mostrar u ocultar un negocio a los Usuarios; ver todas las cuentas. |

**Cuentas de prueba** (se crean solas la primera vez):
- Administrador: `admin@citafacil.com` / `Admin123`
- Cliente (barbería): `barberia@citafacil.com` / `Barberia123`
- Usuario: `usuario@citafacil.com` / `Usuario123`

### Archivos nuevos
| Archivo | Para qué sirve |
|---|---|
| `data/model/User.kt` | Tabla `users` y enum `UserRole` (USUARIO, CLIENTE, ADMINISTRADOR) |
| `data/model/Business.kt` | Tabla `businesses` (nombre, descripción, dirección, teléfono, horario, activo) |
| `data/model/ScheduleRules.kt` | Reglas de horario que comparten Cliente y Usuario: choques, horario de atención y generación de horarios cada 30 min |
| `data/local/UserDao.kt`, `data/local/BusinessDao.kt` | Consultas de usuarios y negocios |
| `data/security/PasswordHasher.kt` | Guarda las contraseñas como hash SHA‑256 con sal, nunca en texto plano |
| `data/validation/Validators.kt` | Validaciones reutilizables de correo, teléfono (10 dígitos) y contraseña |
| `data/repository/AuthRepository.kt` | Registro, inicio de sesión, recordar la sesión y datos iniciales |
| `data/repository/BusinessRepository.kt` | Alta y edición de negocios; crea el negocio junto con la cuenta del dueño |
| `ui/viewmodel/SessionViewModel.kt` | Estado de la sesión y formularios de inicio de sesión y registro |
| `ui/viewmodel/AdminViewModel.kt` | Lógica del panel del Administrador |
| `ui/viewmodel/CustomerViewModel.kt` | Lógica del Usuario: negocios, disponibilidad, solicitar y cancelar |
| `ui/screens/AppRoot.kt` | Decide qué pantallas ve cada rol |
| `ui/screens/auth/AuthScreens.kt` | Pantallas de iniciar sesión y crear cuenta |
| `ui/screens/admin/AdminHomeScreen.kt` | Panel del Administrador (pestañas Negocios y Cuentas) |
| `ui/screens/usuario/UserScreens.kt` | Pantallas del Usuario: Negocios, horarios disponibles y Mis citas |
| `test/.../RolesAndRulesTest.kt` | Pruebas unitarias de horarios, validaciones y contraseñas |

### Archivos modificados
| Archivo | Cambio |
|---|---|
| `MainActivity.kt` | Ahora muestra `AppRoot` (primero se inicia sesión) en lugar de abrir directamente la agenda |
| `data/model/Appointment.kt` | Campos nuevos `businessId` (negocio de la cita) y `requestedByUserId` (Usuario que la pidió) |
| `data/local/AppDatabase.kt` | Versión 1 → 2, tablas nuevas y migración `MIGRATION_1_2` que **conserva las citas existentes** y las asigna a la barbería |
| `data/local/AppointmentDao.kt` | Consultas por negocio y por usuario |
| `data/local/Converters.kt` | Conversión de `UserRole` a texto |
| `data/local/AppPreferences.kt` | Guarda la sesión (`loggedUserId`). El nombre del negocio ya no se guarda aquí: ahora está en la tabla `businesses` |
| `data/repository/AppointmentRepository.kt` | Métodos por negocio y por usuario; los datos de ejemplo se asignan al negocio de quien los carga |
| `ui/viewmodel/AppointmentViewModel.kt` | Trabaja con el negocio activo del Cliente: lista, estadísticas, validación y "vaciar citas" solo de su negocio; valida además el horario de atención; el nombre y teléfono del negocio se guardan en la base de datos |
| `ui/screens/AdaptiveAppointmentApp.kt`, `ui/screens/SettingsScreen.kt` | Tarjeta "Sesión iniciada como Cliente" con el botón **Cerrar sesión** |

### Reglas importantes
- Desde "Crear cuenta" solo se crean cuentas de **Usuario**. Las cuentas de **Cliente** las crea el Administrador al dar de alta un negocio, y la de **Administrador** se crea al iniciar la app por primera vez. Así nadie puede darse permisos de negocio o de administrador.
- Correo único por cuenta. Contraseña de al menos 6 caracteres, con letras y números.
- Antes de guardar una solicitud se vuelve a revisar la base de datos, por si otra persona ocupó ese horario mientras tanto.
- Si el Administrador desactiva un negocio, deja de aparecer a los Usuarios y su Cliente ve un aviso al entrar.
- Por ahora todos los negocios usan el mismo catálogo de servicios (el de la barbería).

## 7. Corrección de compilación: `debug.keystore` no encontrado
**Archivo:** `app/build.gradle.kts` (bloque `buildTypes > debug`)

- **Problema:** el build de depuración exigía el archivo `debug.keystore` en la raíz del proyecto, pero el archivo no venía en el proyecto. Error: `Keystore file '...\debug.keystore' not found` en la tarea `:app:validateSigningDebug`.
- **Solución:** la configuración `debugConfig` solo se usa si el archivo existe. Si no existe, Android Studio firma con su llave de depuración automática.

## 8. Diseño de la pantalla del Usuario y barra de estado
**Archivos:** `ui/screens/usuario/UserScreens.kt`, `ui/screens/auth/AuthScreens.kt`, `ui/screens/AppRoot.kt`

- **Negocios en un cuadro:** cada negocio de la lista tiene borde y sombra. En la pantalla de horarios, los datos del negocio (nombre, descripción, horario de atención, dirección y teléfono) aparecen en un cuadro (`BusinessInfoBox`).
- **Botón "!" junto a "3. Horarios":** abre el diálogo `SlotLegendDialog`, que explica con ejemplos reales: verde = desocupado, palomita = el horario elegido, gris = ocupado, gris tachado = ya pasó. Ese texto ya no aparece fijo en la pantalla.
- Los horarios ocupados y pasados se ven en gris y el horario elegido lleva palomita.
- **Contenido encimado con la barra del teléfono:** las pantallas sin barra superior (Iniciar sesión, Crear cuenta, Cargando y el aviso de negocio desactivado) usan ahora `safeDrawingPadding()`. Así no quedan debajo de la hora, la batería, la barra de navegación ni el teclado.

## 9. Botones encimados con la barra de navegación y horarios por hora
**Archivos:** `ui/screens/usuario/UserScreens.kt`, `ui/screens/AppointmentFormScreen.kt`, `data/model/ScheduleRules.kt`, `test/.../RolesAndRulesTest.kt`

- **Problema:** el botón "Solicitar cita" (Usuario) y la barra "Total Estimado / Guardar Cita" (Cliente) quedaban debajo de los botones del teléfono (≡ ▢ ◁). Esas barras inferiores son un `Surface` propio, que no deja espacio automáticamente para la barra de navegación.
- **Solución:** se agregó `.navigationBarsPadding()` a esas dos barras.
- **Horarios por hora:** `ScheduleRules.SLOT_MINUTES` pasó de `30` a `60`. El Usuario ahora ve 9:00, 10:00, 11:00…
- Se actualizó la prueba unitaria para comprobar que todos los horarios caen en punto.

## 10. Negocios en un cuadro en el panel del Administrador
**Archivo:** `ui/screens/admin/AdminHomeScreen.kt`

- En la pestaña **Negocios**, cada negocio (`BusinessAdminCard`) aparece ahora en un cuadro con borde y sombra, con el mismo estilo que en la vista del Usuario.
- En la pestaña **Cuentas**, cada cuenta (`UserRow`) también tiene borde, para que la presentación sea igual en todo el panel.

## 11. Mapa con OpenStreetMap (gratuito)
**Archivos nuevos:** `ui/components/BusinessMapCard.kt`
**Modificados:** `gradle/libs.versions.toml`, `app/build.gradle.kts`, `data/model/Business.kt`, `data/local/AppDatabase.kt`, `data/repository/AuthRepository.kt`, `ui/screens/usuario/UserScreens.kt`, `ui/viewmodel/AdminViewModel.kt`, `ui/screens/admin/AdminHomeScreen.kt`

- **Librería:** osmdroid 6.1.20 (OpenStreetMap). No necesita clave de API ni tiene costo, a diferencia de Google Maps.
- **Pantalla para agendar del Usuario:** hasta abajo aparece el cuadro **"¿Dónde está?"** con el mapa, un pin, la dirección y la atribución "© OpenStreetMap contributors". Al tocarlo se abre la ubicación en la app de mapas del teléfono (Google Maps, OsmAnd, Waze…). Si no hay ninguna, se abre openstreetmap.org en el navegador.
- **Mis citas:** cada cita tiene el botón **"Cómo llegar"**.
- **Ubicación de la barbería:** C. Cobre 330, La Esperanza, 38864 Moroleón, Gto. Coordenadas: 20.11785633313083, -101.21267292095007, tomadas del enlace de Google Maps.
- **Base de datos:** pasó a la versión 3. `MIGRATION_2_3` agrega `latitude` y `longitude` a `businesses`, pone la ubicación a la barbería y reemplaza la dirección de ejemplo por la real. No se pierden datos.
- **Administrador:** al crear o editar un negocio puede capturar latitud y longitud (opcional, con validación). Si un negocio no tiene ubicación, no se muestra el mapa.
- Los mosaicos del mapa se guardan en la caché interna de la app, así que no hace falta pedir permiso de almacenamiento. Se usa el permiso de Internet que ya tenía la app.

## 12. Cada negocio tiene sus propios servicios
**Problema:** los servicios (Corte, Barba, Tinte…) y los complementos estaban fijos en el código (`BusinessCatalog`), y todas las pantallas leían esa misma lista. Por eso cualquier negocio nuevo mostraba las opciones de la barbería.

**Solución:** los servicios ahora se guardan en la base de datos **por negocio**, y cada Cliente administra los suyos.

**Archivos nuevos:**
| Archivo | Para qué sirve |
|---|---|
| `data/model/BusinessService.kt` | Tabla `business_services`: negocio, nombre, descripción, precio, duración, si es complemento y orden |
| `data/local/BusinessServiceDao.kt` | Consultas del catálogo por negocio |
| `data/repository/BusinessServiceRepository.kt` | Agregar, editar y eliminar servicios |
| `ui/screens/ServicesManagerScreen.kt` | Pantalla del Cliente para administrar servicios y complementos (agregar, editar precio y duración, eliminar) |

**Archivos modificados:**
| Archivo | Cambio |
|---|---|
| `data/local/AppDatabase.kt` | Versión 4. `MIGRATION_3_4` crea la tabla y le pasa a la barbería sus servicios originales, conservando los mismos códigos para que las citas existentes se sigan reconociendo |
| `data/repository/AuthRepository.kt` | En una instalación nueva, la barbería se crea con sus servicios |
| `ui/viewmodel/AppointmentViewModel.kt` | El formulario usa los servicios y complementos del negocio activo (`serviceOptions`, `addonOptions`). Si una cita tiene un servicio que ya se borró, al editarla se conserva el que tenía. "Cargar citas de ejemplo" solo funciona en la barbería |
| `ui/screens/AppointmentFormScreen.kt` | Muestra los servicios del negocio, con un aviso si todavía no hay ninguno |
| `ui/screens/SettingsScreen.kt` | Tarjeta **"Servicios del negocio"** con el conteo y el botón **"Administrar servicios y precios"** |
| `ui/viewmodel/CustomerViewModel.kt`, `ui/screens/usuario/UserScreens.kt` | El Usuario ve los servicios del negocio que eligió |
| `ui/viewmodel/AdminViewModel.kt` | Al crear un negocio, el mensaje recuerda que el dueño debe registrar sus servicios |
| `test/.../RolesAndRulesTest.kt` | Pruebas de los servicios por negocio |

**Notas:**
- Los negocios nuevos empiezan sin servicios. Su Cliente los agrega en *Ajustes → Servicios del negocio*. Mientras no haya servicios, el Usuario ve un aviso en lugar de horarios.
- Borrar un servicio no cambia las citas que ya lo tenían, porque cada cita guarda su propia copia del nombre, el precio y la duración.
- Si un negocio deja su nombre vacío, los mensajes de WhatsApp, SMS y correo ya no dicen "Barbería & Spa CitaFácil".
