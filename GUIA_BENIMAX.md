# Guía de BeniMax

## 1. Dónde está cada cosa

Abre el módulo `app` en Android Studio. Una **Activity** es una pantalla. Su archivo Java decide qué ocurre al pulsar un botón o al recibir una respuesta de Firebase. El XML decide dónde se dibuja ese botón y cómo se ve.

| Si buscas… | Abre… |
|---|---|
| El comportamiento de las pantallas | `app/src/main/java/com/abencar/benimax/` |
| La distribución de una pantalla o de una fila | `app/src/main/res/layout/` |
| Los textos de la interfaz | `app/src/main/res/values/strings.xml` |
| Colores, estilos y tema | `colors.xml`, `styles.xml` y `themes.xml` en `res/values/` |
| Iconos y fondos de tarjetas | `app/src/main/res/drawable/` |
| La pantalla de arranque y el registro de Activities | `app/src/main/AndroidManifest.xml` |
| Dependencias y versiones | `app/build.gradle` y `gradle/libs.versions.toml` |

Cada Activity carga su XML con `setContentView(...)` y localiza los controles con `findViewById(...)`. La biblioteca utiliza una `ListView` que reutiliza las filas al desplazarse.

## 2. Qué hace cada pantalla

| Clase Java | XML principal | Responsabilidad |
|---|---|---|
| `LoginActivity` | `activity_login.xml` | Registra cuentas e inicia sesión con correo y contraseña. Al entrar correctamente abre el Dashboard y cierra el login. |
| `MainActivity` | `activity_main.xml` | Muestra la rutina de hoy, el entrenamiento pendiente, las rutinas y la actividad semanal. |
| `PlanActivity` | `activity_plan.xml` | Organiza la semana y permite empezar una rutina. |
| `CrearRutinaActivity` | `activity_crear_rutina.xml`, `item_rutina.xml` y `dialogo_objetivos.xml` | Crea y edita el plan. El selector mantiene las filas de catálogo de `item_ejercicio.xml`. |
| `BibliotecaActivity` | `activity_biblioteca.xml`, `item_biblioteca.xml` y `ficha_ejercicio.xml` | Busca, filtra y muestra fichas sin tener que crear una rutina. |
| `MiProgresoActivity` | `activity_mi_progreso.xml`, `cabecera_progreso.xml`, `item_peso.xml` y `pie_progreso.xml` | Reúne peso corporal, actividad, calendario, cargas y objetivos. |
| `PerfilActivity` | `activity_perfil.xml` | Permite editar identidad y preferencias, consultar objetivos y cerrar sesión. |
| `MisRutinasActivity` | `activity_mis_rutinas.xml` e `item_rutina.xml` | Según el acceso elegido, muestra el gestor con menús o el selector de entrenamiento con vista previa. |
| `EntrenamientoActivity` | `pantallas_entrenamiento.xml` y `activity_entrenamiento.xml` | Registra series, controla el descanso y muestra el resumen. Al confirmar el cierre intenta guardar la sesión. |
| `HistorialActivity` | `activity_historial.xml` e `item_rutina.xml` | Muestra las sesiones finalizadas, la actividad semanal y la evolución de las cargas. |

## 3. Sigue una pulsación desde el Dashboard

El login ya envía al usuario a `MainActivity`. Un **Intent** indica qué Activity debe abrir Android y puede llevar datos. En `MainActivity.configurarAccesos()` puedes seguir los siete botones.

| Acción | Qué se abre | Qué ocurre después |
|---|---|---|
| **Elegir rutina** o **Entrenar** | `MisRutinasActivity` con `EXTRA_ENTRENAR` | Muestra las activas. Al pulsar **Iniciar entrenamiento** vuelve a comprobar el plan con el servidor y lo envía a `EntrenamientoActivity` mediante `Rutina.EXTRA`. |
| **Mis rutinas** | `MisRutinasActivity` | Toca una tarjeta para consultar. El menú permite editar o archivar. En **Rutinas archivadas** se puede restaurar. |
| **Crear rutina** | `CrearRutinaActivity` | El usuario escribe un nombre y pulsa **Añadir ejercicio** para abrir el catálogo. |
| **Mi progreso** | `MiProgresoActivity` | Consulta el historial personal. Tras una lectura autorizada, **Registrar** permite guardar el peso actual. |
| **Historial** | `HistorialActivity` | Muestra las sesiones por fecha de cierre. Pulsa una para consultar el detalle o elige **Evolución de cargas y récords** para consultar un ejercicio. |
| **Biblioteca de ejercicios** | `BibliotecaActivity` | Pulsa una tarjeta para ver su ficha. Atrás conserva la búsqueda. **Añadir a rutina** abre la selección de rutina y el editor. Revisa los objetivos antes de guardar. |

En el editor, toca un ejercicio para cambiar las series, las repeticiones y los segundos de descanso. Su menú permite subirlo, bajarlo o quitarlo del borrador. **Guardar cambios** confirma el plan. La biblioteca y el selector comparten `CatalogoEjercicios.cargar()`. Cada pantalla permite reintentar la lectura si falla.

## 4. Cómo se conecta con Firebase

`app/google-services.json` identifica la aplicación `com.abencar.benimax` del proyecto `benimax`. El plugin de Google Services procesa ese archivo al compilar. El código obtiene Firebase Authentication con `FirebaseAuth.getInstance()` y la base de datos por defecto con `FirebaseFirestore.getInstance()`.

Authentication identifica al usuario que ha iniciado sesión. `getCurrentUser()` devuelve ese usuario y `getUid()` devuelve su identificador. Al listar rutinas, por ejemplo, la app parte de ese UID y lee la colección `rutinas` bajo su ruta privada. Las reglas de Firestore deciden qué operaciones acepta el servidor. Las copias del proyecto están en `firestore.rules` y `firebase.json`.

## 5. Qué datos se leen y se guardan

| Ruta | Datos que usa el código | Dónde seguir la operación |
|---|---|---|
| `catalogo_ejercicios/{id}` | Lee `nombre` y aprovecha los campos opcionales disponibles. | `CatalogoEjercicios.cargar()` y `EjercicioCatalogo` |
| `usuarios/{uid}/pesos/{registroId}` | Registro privado con `pesoGramos` y `fecha` del servidor. El historial solicita hasta 31 mediciones por consulta. | `HistorialPeso` y `RegistroPeso` |
| `usuarios/{uid}/rutinas/{rutinaId}` | Conserva `nombre`, `ejercicios` y `fecha`. Añade `objetivos` por posición y `archivada`. Una rutina antigua se considera activa con tres series por ejercicio y repeticiones sin definir. | `Rutina.leer()`, `Rutina.datosPlan()` y `RutinasUsuario` |
| `usuarios/{uid}/rutinas/{rutinaId}/series/{serieId}` | Guarda `ejercicio` y `Serie`. El resto depende del tipo de registro (apartado 10). La S de `Serie` es mayúscula en los documentos existentes. | `EntrenamientoActivity.guardarSerie()` y `RegistroSeries.guardar()` |
| `usuarios/{uid}/sesiones/{sesionId}` | Cierre independiente con los datos de la rutina y las series confirmadas. La ruta requiere permisos propios. | `RegistroSeries.finalizar()`, `SesionGuardada` e `HistorialSesiones` |

Las altas de rutinas usan `add(...)`. Al editar, archivar o restaurar, una transacción compara la versión abierta con la del servidor antes de actualizar el mismo documento. Los permisos se definen en [firestore.rules](firestore.rules). Cada serie utiliza `set(...)` con un identificador estable para los reintentos. En el catálogo, el botón de selección se habilita cuando ya hay nombres que mostrar.

### Historial de entrenamientos

El primer botón de finalización abre un resumen provisional. Desde ahí se puede continuar o confirmar el cierre. Solo el cierre con series confirmadas crea una sesión. Al reintentar, la transacción consulta el mismo identificador y comprueba el contenido antes de crear el documento. Se piden como máximo 21 sesiones por consulta para mostrar 20 y detectar si hay otra página. Consulta el [informe de la fase 4](docs/INFORME_FASE_4.md) y las [comprobaciones de Firestore](docs/VERIFICACION_FIRESTORE.md).

### Mi progreso

`RegistroPeso` convierte la entrada en kilos, con coma o punto, a gramos enteros. `HistorialPeso` comprueba la cuenta activa, utiliza el UID en la ruta y conserva el envío durante los cambios de orientación. El historial consulta el servidor de 30 en 30. La gráfica incluye las mediciones del periodo seleccionado. La diferencia se calcula entre las dos más recientes y puede ser positiva, negativa o cero.

Las reglas de peso corporal permiten listar las mediciones del titular y crear registros con hora del servidor. Si se deniega el acceso, la app desactiva el guardado y permite volver a consultar. Las propuestas de fases anteriores se conservan como referencia histórica. El archivo que utiliza `firebase.json` es [firestore.rules](firestore.rules).

### Campos opcionales de la biblioteca

Los documentos con un `nombre` de tipo texto siguen funcionando. La aplicación no añade campos al catálogo. Cuando haya contenido revisado, quien administre el catálogo podrá incorporarlo al documento del ejercicio correspondiente.

| Campo | Formato admitido | Uso |
|---|---|---|
| `grupoMuscular` | Texto | Tarjeta, ficha, búsqueda y filtro por grupo. |
| `equipamiento` | Texto | Tarjeta, ficha, búsqueda y filtro por equipo. |
| `musculos` | Texto o lista de textos | Ficha y búsqueda. |
| `ejecucion` | Texto | Instrucciones de la ficha. |
| `imagenUrl` | URL HTTPS de descarga de Firebase Storage del proyecto | Miniatura y foto. Usa una imagen de hasta 2 MiB. Si falla se intenta mostrar la miniatura de YouTube. Sin imagen disponible aparece la mancuerna. |
| `youtubeUrl` | Enlace HTTPS a un vídeo de YouTube | Admite enlaces de vídeos, Shorts, vídeos insertados y enlaces cortos de youtu.be. |
| `videoUrl` | URL HTTPS de descarga de Firebase Storage del proyecto | Abre la demostración propia al pulsar el botón. |

También se admiten `imagenStoragePath` y `videoStoragePath` del proyecto. Consulta la [guía de la biblioteca](docs/GUIA_BIBLIOTECA.md). YouTube se reproduce dentro de BeniMax y ofrece apertura externa si falla la integración.

Los filtros se construyen a partir de los valores encontrados. Si no existen se ocultan. Para probar la compatibilidad usa `EjercicioCatalogoTest`, que trabaja con datos de prueba en memoria.

## 6. Cómo funciona el saludo y el resumen

Al entrar o volver al Dashboard, `MainActivity.onStart()` comprueba la sesión. Si falta, abre el login. Si hay usuario, lee `getDisplayName()` de Firebase Authentication. Cuando ese nombre contiene texto, el saludo lo incluye. Las cuentas creadas con el formulario actual solo proporcionan correo y contraseña, por lo que es normal ver **¡Hola!**.

El Dashboard escucha las rutinas del usuario mientras está visible. Cuenta las activas y, cuando hay fechas válidas y una fecha más reciente inequívoca, muestra la última creada de ese grupo. Si la información procede de la caché o hay escrituras pendientes, indica el estado de sincronización. Una rutina puede utilizarse varias veces y su fecha de creación no indica cuándo se entrenó.

La semana empieza el lunes según el reloj local. Se suman las duraciones de las sesiones cerradas esa semana, aunque la rutina esté archivada. El último entrenamiento puede ser anterior a la semana actual. Si falla la consulta, comprueba la conexión antes de interpretar el resumen.

## 7. Tu primera modificación

Para cambiar **Elegir rutina** por otro texto, busca `dashboard_elegir_rutina` en `strings.xml`. En `activity_main.xml` verás que `btnComenzarEntreno` utiliza ese recurso. La pulsación seguirá llegando al mismo lugar porque Java utiliza el ID del botón.

Para cambiar los seis accesos a la vez, edita `AccesoDashboard` en `styles.xml`. El acento del Dashboard se llama `lima` en `colors.xml`. Para mover una tarjeta, abre `activity_main.xml` en la vista **Split** de Android Studio y observa el resultado junto al XML.

## 8. Cómo ampliar la aplicación

1. Identifica el dato o la acción que quieres ofrecer. Comprueba primero si una Activity ya lo resuelve, como ocurre con el catálogo.
2. Si reutilizas una pantalla, añade el control a su XML, el texto a `strings.xml` y la acción en su Activity. Si necesitas una pantalla nueva, crea una Activity Java con su XML y regístrala en el manifiesto.
3. Si la acción utiliza datos personales, localiza la ruta que corresponde al UID. Haz la lectura en la pantalla que necesita los datos y contempla carga, resultado vacío y error.
4. Compila y ejecuta las pruebas desde la raíz. En Windows, usa `.\gradlew.bat assembleDebug --offline` y `.\gradlew.bat testDebugUnitTest --offline`. El modo sin conexión requiere tener ya descargadas las dependencias.
5. Con un dispositivo o emulador, ejecuta `.\gradlew.bat connectedDebugAndroidTest --offline`. La prueba instrumentada de origen comprueba el paquete. Para comprobar la integración real, inicia sesión y recorre **Entrenar → elegir una rutina con ejercicios**, **Crear rutina** y **Biblioteca de ejercicios**. En la biblioteca, prueba tanto volver con Atrás como seleccionar un ejercicio.

## 9. Cómo usar la fase 7

1. En **Plan semanal**, toca un día y elige una rutina activa, **Día de descanso** o **Sin programar**. Vuelve a tocarlo para cambiarlo o pulsa **Entrenar ahora** en el diálogo del día asignado. La pauta se repite cada semana. El día se marca como completado cuando el historial confirma el cierre de esa misma rutina en esa fecha.
2. En **Mis rutinas**, abre el menú y elige **Duplicar rutina**. Cambia el nombre y guarda. La copia obtiene su propio identificador y conserva los objetivos. Las sesiones siguen vinculadas a la original.
3. En el editor configura el descanso de cada ejercicio entre 0 y 3600 segundos. Si una rutina antigua no indica descanso, se aplican 120 segundos. Los cambios durante el entrenamiento solo afectan a esa sesión.
4. En el entrenamiento, **Reutilizar serie** rellena el formulario con una serie de la última sesión del mismo movimiento. Revisa peso, repeticiones y RIR antes de registrar. La coincidencia se hace por nombre de ejercicio y tipo de registro.
5. Para interrumpir, usa **Guardar y salir** en el resumen. Vuelve al Dashboard y pulsa **Continuar entrenamiento**. El tiempo fuera de la aplicación cuenta y el descanso activo puede haber terminado. Si estaba en pausa, seguirá pausado.

El calendario y el borrador se guardan por cuenta en este dispositivo. Solo hay un entrenamiento pendiente por cuenta. Termínalo antes de cambiar de rutina. No borres los datos locales ni desinstales la aplicación si quieres recuperarlo. Las rutinas y sesiones finalizadas siguen en Firestore.

Consulta el [informe de la fase 7](docs/INFORME_FASE_7.md) para ver las pruebas, el catálogo y las limitaciones.

## 10. Perfil, objetivos y progreso

La barra inferior conecta **Inicio**, **Entrenar**, **Biblioteca**, **Progreso** y **Perfil**. Desde Inicio se mantienen Mis rutinas, el editor, el historial y el plan semanal. Durante un entrenamiento se conservan los controles propios de la sesión.

### Personalizar la cuenta

En **Perfil** cambia tu nombre y pulsa **Guardar perfil**. El avatar utiliza las iniciales. Para modificar el correo, pulsa **Cambiar correo**, introduce el nuevo y abre el enlace que recibas. Si Firebase requiere una sesión reciente, cierra sesión y vuelve a entrar antes de intentarlo.

El nombre y el correo pertenecen a Firebase Authentication. La edad y la altura opcionales, el nivel, las preferencias, el descanso y los objetivos quedan en este dispositivo por UID. Cerrar sesión conserva los ajustes. Desinstalar o borrar los datos de la app los elimina. El descanso del perfil solo se aplica al añadir ejercicios nuevos, tanto desde el editor como desde la biblioteca.

### Interpretar Progreso

- El selector filtra las sesiones por fecha local de cierre y la gráfica y lista de peso por fecha de medición. Los últimos 7 días incluyen hoy y los seis días naturales anteriores. Se aplica el mismo criterio a 30 y 90 días. El peso actual y la variación siempre comparan los dos registros más recientes disponibles.
- Un entrenamiento cerrado cuenta una vez por identificador. Dos sesiones el mismo día cuentan como dos entrenamientos y un día activo. El calendario resalta ese día una vez. La duración incluye los descansos.
- Cada serie suma una unidad a su grupo principal según el nombre del ejercicio en el catálogo actual. Los músculos secundarios no vuelven a sumarse. Si falta la referencia aparece **Sin clasificar**.
- El volumen suma los kilos multiplicados por las repeticiones de cada serie con carga. En **Evolución y récords** elige un ejercicio para ver el máximo de cada sesión, el mejor del periodo y el récord histórico de carga positiva. La gráfica aparece a partir de dos sesiones del ejercicio.
- **Añadir objetivo** permite elegir días de entrenamiento de la semana actual (lunes a domingo), máximo histórico en kg de un ejercicio o sesiones acumuladas. No dependen del filtro del gráfico. Toca una meta para cambiar la cifra o eliminarla con confirmación. No hay metas de peso corporal automáticas.

### Elegir cómo registrar una serie

Toca el ejercicio en el editor de rutinas y abre el selector de registro. Al cambiar entre repeticiones y tiempo, vuelve a indicar la cantidad para evitar conversiones accidentales.

| Registro | Durante el entrenamiento | Datos de la serie en Firestore |
|---|---|---|
| Peso y repeticiones | Introduce kg, repeticiones y RIR. | Se conserva el formato original con `peso`, `reps` y `rir`. |
| Solo repeticiones | Introduce repeticiones y RIR sin rellenar peso. | `tipo=libre`, `reps`, `rir`. |
| Duración | Indica segundos o usa la cuenta atrás. Puedes pausarla o detenerla. Confirma la cantidad realizada antes de guardar. | `tipo=tiempo`, `segundos`. |

Las planchas frontal y lateral nuevas empiezan en modo duración. Las rutinas anteriores siguen en el modo original hasta que las edites. El tiempo de trabajo y el de descanso tienen relojes independientes. El formato de sesión conserva sus campos principales. La versión anterior de la app puede no interpretar series nuevas, así que actualiza los dispositivos que compartan la cuenta antes de usar los modos nuevos.

Consulta [INFORME_FASE_8.md](docs/INFORME_FASE_8.md) para ver el detalle de las verificaciones.

## 11. Fase 9: peso, rutinas y entrenamiento

- **Perfil → Peso corporal**: escribe los kg con coma o punto y pulsa Registrar. El dato se guarda en la misma colección privada de Progreso; no hay otro historial. Ambos apartados actualizan la última medición. La lista muestra también la diferencia con el registro anterior cuando está disponible.
- **Progreso**: las tarjetas resumen los datos del periodo elegido. Las barras suman solo series efectivas al grupo principal y la comparación usa los días inmediatamente anteriores. El calendario distingue sesiones, plan actual, descansos y hoy; no reconstruye calendarios antiguos.
- **Explorar rutinas** desde Mis rutinas o Entrenar: busca por nombre o equipamiento, selecciona un día de una plantilla y consulta sus ejercicios. Añadir abre el editor existente; guarda una copia independiente y asígnala al Planificador si quieres. Las duraciones son orientativas y las cargas deben adaptarse al usuario.
- **Cambiar ejercicio** durante una sesión: se ofrecen ejercicios del mismo grupo confirmado y se prioriza el mismo equipamiento. Escoge el tipo de registro y si quieres aplicar el cambio solo a la sesión o también a la rutina. Las series anteriores conservan el movimiento ejecutado. Si el guardado de la rutina falla, el cambio sigue siendo local a la sesión.
- **Calentamiento**: marca el tipo antes de guardar una serie. Se conserva en el historial pero no cuenta para las series efectivas, volumen, distribución muscular ni récords. Los documentos antiguos sin el indicador siguen siendo efectivos.
- **Notas**: pulsa Notas en el ejercicio actual para guardar, editar o eliminar tus recordatorios. Son privadas por UID en este dispositivo y no se sincronizan con otros dispositivos.
- El resumen de cierre muestra métricas y marcas comparables con sesiones anteriores. No se declaran récords sin historial previo verificable. Los reintentos mantienen el mismo identificador.

La biblioteca dispone de 60 ejercicios en Firestore. Los 20 incorporados en esta fase tienen su propia ficha y vídeo con miniatura, probados en Android.

Consulta [INFORME_FASE_9.md](docs/INFORME_FASE_9.md).
## Fase 10 — Espacios personal y entrenador

- Desde Perfil, entra en **Modo entrenador** para crear un código privado de 24 horas, o en **Mi entrenador** para consultar y aceptar/rechazar una invitación. El nombre mostrado es declarado por cada usuario; no acredita ninguna titulación.
- El entrenador selecciona una rutina existente, un día y unas indicaciones. El cliente recibe una propuesta independiente y puede rechazarla o guardar una copia con referencia a la propuesta. Puede asignarla al Planificador manualmente. Una actualización se envía como nueva propuesta, nunca sobrescribe la anterior.
- El cliente puede compartir y retirar individualmente una sesión completa con observaciones. El entrenador solo ve los datos compartidos, no el historial privado, peso, notas ni perfil. Revocar bloquea el acceso futuro; por seguridad, una misma pareja no puede reactivar automáticamente un vínculo revocado.
- Desde Configuración se puede cerrar sesión, consultar la cuenta, gestionar permisos de notificaciones del sistema, abrir Instagram @benimax.app e importar rutinas mediante JSON BeniMax v1.
- La sesión de Firebase Auth se conserva al volver a abrir la app. El botón Google requiere activar el proveedor, registrar la huella SHA-1 del certificado correcto y descargar la configuración actualizada. No requiere contratar Storage.
- Importación: los identificadores se generan a partir del origen y el identificador de la rutina. Se usan transacciones y se mantienen documentos que ya existen. Las cargas y repeticiones individuales de Liftoff quedan en seriesOrigen como datos de origen, no como sesiones ejecutadas.
- Para reproducir las comprobaciones de reglas, inicia el emulador de Firestore en 127.0.0.1:18666 con proyecto demo-benimax y ejecuta docs/pruebas_seguridad_fase10.py. No uses credenciales reales en el emulador.

Consulta [INFORME_FASE_10.md](docs/INFORME_FASE_10.md).
