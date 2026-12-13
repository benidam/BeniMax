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
| `MainActivity` | `activity_main.xml` | Muestra el saludo, la tarjeta de entrenamiento, los cinco accesos y el resumen de actividad. |
| `CrearRutinaActivity` | `activity_crear_rutina.xml` | Carga el catálogo, permite elegir ejercicios y guarda una rutina con nombre. Cada ejercicio elegido ocupa una fila `item_ejercicio.xml`. |
| `BibliotecaActivity` | `activity_biblioteca.xml`, `item_biblioteca.xml` y `ficha_ejercicio.xml` | Busca, filtra y muestra fichas sin tener que crear una rutina. |
| `MiProgresoActivity` | `activity_mi_progreso.xml`, `cabecera_progreso.xml`, `item_peso.xml` y `pie_progreso.xml` | Registra y consulta el peso corporal del titular. `GraficaPeso` dibuja la evolución. |
| `MisRutinasActivity` | `activity_mis_rutinas.xml` | Lee las rutinas del usuario y crea un botón `item_rutina.xml` por rutina. Al pulsarlo abre el entrenamiento si contiene ejercicios. |
| `EntrenamientoActivity` | `activity_entrenamiento.xml` | Registra peso, repeticiones y RIR de cada serie. Inicia el descanso tras el guardado y permite pasar al siguiente ejercicio. |

## 3. Sigue una pulsación desde el Dashboard

El login ya envía al usuario a `MainActivity`. Un **Intent** indica qué Activity debe abrir Android y puede llevar datos. En `MainActivity.configurarAccesos()` puedes seguir los seis botones.

| Acción | Qué se abre | Qué ocurre después |
|---|---|---|
| **Elegir rutina**, **Entrenar** o **Mis rutinas** | `MisRutinasActivity` | El usuario elige una rutina. La pantalla pasa su ID y su lista de ejercicios a `EntrenamientoActivity` con las claves `CLAVE_ID_RUTINA` y `CLAVE_LISTA_EJ`. |
| **Crear rutina** | `CrearRutinaActivity` | El usuario escribe un nombre y pulsa **Añadir ejercicio** para abrir el catálogo. |
| **Mi progreso** | `MiProgresoActivity` | Consulta el historial personal. Tras una lectura autorizada, **Registrar** permite guardar el peso actual. |
| **Biblioteca de ejercicios** | `BibliotecaActivity` | Pulsa una tarjeta para ver su ficha. Atrás conserva la búsqueda. **Crear rutina con este ejercicio** envía el nombre en `EXTRA_EJERCICIO`. Solo **Guardar rutina** escribe el borrador en Firestore. |

Los tres botones de entrenamiento y rutinas comparten la acción `elegirRutina`. Entrar directamente en `EntrenamientoActivity` saltaría el paso que proporciona el ID y los ejercicios. La biblioteca y el selector comparten `CatalogoEjercicios.cargar()`. Cada pantalla permite reintentar la lectura si falla.

## 4. Cómo se conecta con Firebase

`app/google-services.json` identifica la aplicación `com.abencar.benimax` del proyecto `benimax`. El plugin de Google Services procesa ese archivo al compilar. El código obtiene Firebase Authentication con `FirebaseAuth.getInstance()` y la base de datos por defecto con `FirebaseFirestore.getInstance()`.

Authentication identifica al usuario que ha iniciado sesión. `getCurrentUser()` devuelve ese usuario y `getUid()` devuelve su identificador. Al listar rutinas, por ejemplo, la app parte de ese UID y lee la colección `rutinas` bajo su ruta privada. Las reglas de Firestore deciden qué operaciones acepta el servidor. Las copias del proyecto están en `firestore.rules` y `firebase.json`.

## 5. Qué datos se leen y se guardan

| Ruta | Datos que usa el código | Dónde seguir la operación |
|---|---|---|
| `catalogo_ejercicios/{id}` | Lee `nombre` y aprovecha los campos opcionales disponibles. | `CatalogoEjercicios.cargar()` y `EjercicioCatalogo` |
| `usuarios/{uid}/pesos/{registroId}` | Ruta propuesta de peso corporal con `pesoGramos` y `fecha` del servidor. Pendiente de autorización de reglas. | `HistorialPeso` y `RegistroPeso` |
| `usuarios/{uid}/rutinas/{rutinaId}` | Al guardar, crea un documento con `nombre`, la lista `ejercicios` y `fecha` de creación. Al listar, recupera el ID del documento y los ejercicios de la rutina. | `CrearRutinaActivity.configurarBotonGuardar()` y `MisRutinasActivity.onCreate()` |
| `usuarios/{uid}/rutinas/{rutinaId}/series/{serieId}` | Guarda `ejercicio`, `Serie`, `peso`, `reps` y `rir`. La S de `Serie` es mayúscula en los documentos existentes. | `EntrenamientoActivity.guardarSerie()` y `RegistroSeries.guardar()` |

Las rutinas usan `add(...)`. Cada serie utiliza `set(...)` con un identificador estable para los reintentos. Para leer, llama a `get()` y procesa el resultado en un callback. Es una operación asíncrona. En el catálogo, el botón de selección se habilita cuando ya hay nombres que mostrar.

### Mi progreso

`RegistroPeso` convierte la entrada en kilos, con coma o punto, a gramos enteros. `HistorialPeso` comprueba la cuenta activa, utiliza el UID en la ruta y conserva el envío durante los cambios de orientación. El historial consulta el servidor de 30 en 30. La gráfica muestra hasta las 30 últimas mediciones. La diferencia se calcula entre las dos más recientes y puede ser positiva, negativa o cero.

La copia local de reglas todavía no incluye la nueva ruta. Si se deniega el acceso, la app desactiva el guardado y permite volver a consultar. La [propuesta de permisos](docs/PROPUESTA_PESOS.md) incluye las pruebas pendientes con dos cuentas.

### Campos opcionales de la biblioteca

Los documentos con un `nombre` de tipo texto siguen funcionando. La aplicación no añade campos al catálogo. Cuando haya contenido revisado, quien administre el catálogo podrá incorporarlo al documento del ejercicio correspondiente.

| Campo | Formato admitido | Uso |
|---|---|---|
| `grupoMuscular` | Texto | Tarjeta, ficha, búsqueda y filtro por grupo. |
| `equipamiento` | Texto | Tarjeta, ficha, búsqueda y filtro por equipo. |
| `musculos` | Texto o lista de textos | Ficha y búsqueda. |
| `ejecucion` | Texto | Instrucciones de la ficha. |
| `imagenUrl` | URL HTTPS de descarga de Firebase Storage del proyecto | Miniatura y foto. Usa una imagen de hasta 2 MiB. Si falta o falla se mantiene la mancuerna. |
| `youtubeUrl` | Enlace HTTPS a un vídeo de YouTube | Admite enlaces de vídeos, Shorts, vídeos insertados y enlaces cortos de youtu.be. |
| `videoUrl` | URL HTTPS de descarga de Firebase Storage del proyecto | Abre la demostración propia al pulsar el botón. |

Para Storage usa la URL de descarga de un archivo del proyecto con el parámetro `alt=media`. Las rutas `gs://` requieren otra integración. Reserva estas URL para material que puedas compartir con los usuarios del catálogo. La aplicación abre los vídeos mediante una aplicación externa y solo cuando los solicita el usuario.

Los filtros se construyen a partir de los valores encontrados. Si no existen se ocultan. Para probar la compatibilidad usa `EjercicioCatalogoTest`, que trabaja con datos de prueba en memoria.

## 6. Cómo funciona el saludo y el resumen

Al entrar o volver al Dashboard, `MainActivity.onStart()` comprueba la sesión. Si falta, abre el login. Si hay usuario, lee `getDisplayName()` de Firebase Authentication. Cuando ese nombre contiene texto, el saludo lo incluye. Las cuentas creadas con el formulario actual solo proporcionan correo y contraseña, por lo que es normal ver **¡Hola!**.

El Dashboard escucha las rutinas del usuario mientras está visible. Muestra su cantidad y, cuando hay fechas válidas y una fecha más reciente inequívoca, el nombre de la última rutina creada. Si la información procede de la caché o hay escrituras pendientes, indica el estado de sincronización. Una rutina puede utilizarse varias veces y su fecha de creación no indica cuándo se entrenó.

## 7. Tu primera modificación

Para cambiar **Elegir rutina** por otro texto, busca `dashboard_elegir_rutina` en `strings.xml`. En `activity_main.xml` verás que `btnComenzarEntreno` utiliza ese recurso. La pulsación seguirá llegando al mismo lugar porque Java utiliza el ID del botón.

Para cambiar los cinco accesos a la vez, edita `AccesoDashboard` en `styles.xml`. El acento del Dashboard se llama `lima` en `colors.xml`. Para mover una tarjeta, abre `activity_main.xml` en la vista **Split** de Android Studio y observa el resultado junto al XML.

## 8. Cómo ampliar la aplicación

1. Identifica el dato o la acción que quieres ofrecer. Comprueba primero si una Activity ya lo resuelve, como ocurre con el catálogo.
2. Si reutilizas una pantalla, añade el control a su XML, el texto a `strings.xml` y la acción en su Activity. Si necesitas una pantalla nueva, crea una Activity Java con su XML y regístrala en el manifiesto.
3. Si la acción utiliza datos personales, localiza la ruta que corresponde al UID. Haz la lectura en la pantalla que necesita los datos y contempla carga, resultado vacío y error.
4. Compila y ejecuta las pruebas desde la raíz. En Windows, usa `.\gradlew.bat assembleDebug --offline` y `.\gradlew.bat testDebugUnitTest --offline`. El modo sin conexión requiere tener ya descargadas las dependencias.
5. Con un dispositivo o emulador, ejecuta `.\gradlew.bat connectedDebugAndroidTest --offline`. La prueba instrumentada de origen comprueba el paquete. Para comprobar la integración real, inicia sesión y recorre **Entrenar → elegir una rutina con ejercicios**, **Crear rutina** y **Biblioteca de ejercicios**. En la biblioteca, prueba tanto volver con Atrás como seleccionar un ejercicio.
