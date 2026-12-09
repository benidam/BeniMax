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

El proyecto tiene cinco Activities. Cada una carga su XML con `setContentView(...)` y localiza los controles por su ID con `findViewById(...)`. Las listas utilizan botones, vistas de texto y el selector estándar de Android. Puedes seguir el flujo completo sin pasar por Fragments, adaptadores propios ni clases de modelo.

## 2. Qué hace cada pantalla

| Clase Java | XML principal | Responsabilidad |
|---|---|---|
| `LoginActivity` | `activity_login.xml` | Registra cuentas e inicia sesión con correo y contraseña. Al entrar correctamente abre el Dashboard y cierra el login. |
| `MainActivity` | `activity_main.xml` | Muestra el saludo, la tarjeta de entrenamiento, los cuatro accesos y el resumen de actividad. |
| `CrearRutinaActivity` | `activity_crear_rutina.xml` | Carga el catálogo, permite elegir ejercicios y guarda una rutina con nombre. Cada ejercicio elegido ocupa una fila `item_ejercicio.xml`. |
| `MisRutinasActivity` | `activity_mis_rutinas.xml` | Lee las rutinas del usuario y crea un botón `item_rutina.xml` por rutina. Al pulsarlo abre el entrenamiento si contiene ejercicios. |
| `EntrenamientoActivity` | `activity_entrenamiento.xml` | Registra peso, repeticiones y RIR de cada serie. Inicia el descanso tras el guardado y permite pasar al siguiente ejercicio. |

## 3. Sigue una pulsación desde el Dashboard

El login ya envía al usuario a `MainActivity`. Un **Intent** indica qué Activity debe abrir Android y puede llevar datos. En `MainActivity.configurarAccesos()` puedes seguir los cinco botones.

| Acción | Qué se abre | Qué ocurre después |
|---|---|---|
| **Elegir rutina**, **Entrenar** o **Mis rutinas** | `MisRutinasActivity` | El usuario elige una rutina. La pantalla pasa su ID y su lista de ejercicios a `EntrenamientoActivity` con las claves `CLAVE_ID_RUTINA` y `CLAVE_LISTA_EJ`. |
| **Crear rutina** | `CrearRutinaActivity` | El usuario escribe un nombre y pulsa **Añadir ejercicio** para abrir el catálogo. |
| **Biblioteca de ejercicios** | El selector de `CrearRutinaActivity` | El Intent lleva `EXTRA_ABRIR_CATALOGO`. Al terminar la carga se abre el selector. Atrás lo cierra y vuelve al Dashboard. Elegir un ejercicio lo añade al borrador de una rutina. Solo **Guardar rutina** escribe ese borrador en Firestore. |

Los tres botones de entrenamiento y rutinas comparten la acción `elegirRutina`. Entrar directamente en `EntrenamientoActivity` saltaría el paso que proporciona el ID y los ejercicios. La biblioteca también reutiliza una operación existente. Si la lectura falla, el usuario puede reintentarla desde el formulario.

## 4. Cómo se conecta con Firebase

`app/google-services.json` identifica la aplicación `com.abencar.benimax` del proyecto `benimax`. El plugin de Google Services procesa ese archivo al compilar. El código obtiene Firebase Authentication con `FirebaseAuth.getInstance()` y la base de datos por defecto con `FirebaseFirestore.getInstance()`.

Authentication identifica al usuario que ha iniciado sesión. `getCurrentUser()` devuelve ese usuario y `getUid()` devuelve su identificador. Al listar rutinas, por ejemplo, la app parte de ese UID y lee la colección `rutinas` bajo su ruta privada. Las reglas de Firestore deciden qué operaciones acepta el servidor. Las copias del proyecto están en `firestore.rules` y `firebase.json`.

## 5. Qué datos se leen y se guardan

| Ruta | Datos que usa el código | Dónde seguir la operación |
|---|---|---|
| `catalogo_ejercicios/{id}` | Lee `nombre` como texto. El selector recibe los nombres válidos cuando termina la lectura. | `CrearRutinaActivity.cargarCatalogo()` y `leerNombres()` |
| `usuarios/{uid}/rutinas/{rutinaId}` | Al guardar, crea un documento con `nombre`, la lista `ejercicios` y `fecha` de creación. Al listar, recupera el ID del documento y los ejercicios de la rutina. | `CrearRutinaActivity.configurarBotonGuardar()` y `MisRutinasActivity.onCreate()` |
| `usuarios/{uid}/rutinas/{rutinaId}/series/{serieId}` | Guarda `ejercicio`, `Serie`, `peso`, `reps` y `rir`. La S de `Serie` es mayúscula en los documentos existentes. | `EntrenamientoActivity.guardarSerie()` |

Para escribir, el código reúne campos en un `Map` y llama a `add(...)`. Para leer, llama a `get()` y procesa el resultado en un callback. Es una operación asíncrona. En el catálogo, el botón de selección se habilita cuando ya hay nombres que mostrar.

## 6. Cómo funciona el saludo y el resumen

Al entrar o volver al Dashboard, `MainActivity.onStart()` comprueba la sesión. Si falta, abre el login. Si hay usuario, lee `getDisplayName()` de Firebase Authentication. Cuando ese nombre contiene texto, el saludo lo incluye. Las cuentas creadas con el formulario actual solo proporcionan correo y contraseña, por lo que es normal ver **¡Hola!**.

El Dashboard realiza **cero consultas a Firestore**. La fecha de una rutina indica cuándo se diseñó. Puedes usar esa misma rutina varias veces. Las series guardadas carecen de fecha y de un identificador que las agrupe por entrenamiento. Con esos datos, contar rutinas o series daría un total de sesiones incorrecto.

Por eso **Entrenamientos registrados**, **Actividad semanal** y **Último entrenamiento** muestran **Sin datos**. En el XML tienen los IDs `tvEntrenamientosRegistrados`, `tvActividadSemanal` y `tvUltimoEntrenamiento`. Si más adelante incorporas un historial de sesiones fechadas, esos son los tres campos que podrás rellenar.

## 7. Tu primera modificación

Para cambiar **Elegir rutina** por otro texto, busca `dashboard_elegir_rutina` en `strings.xml`. En `activity_main.xml` verás que `btnComenzarEntreno` utiliza ese recurso. La pulsación seguirá llegando al mismo lugar porque Java utiliza el ID del botón.

Para cambiar los cuatro accesos a la vez, edita `AccesoDashboard` en `styles.xml`. El acento del Dashboard se llama `lima` en `colors.xml`. Para mover una tarjeta, abre `activity_main.xml` en la vista **Split** de Android Studio y observa el resultado junto al XML.

## 8. Cómo ampliar la aplicación

1. Identifica el dato o la acción que quieres ofrecer. Comprueba primero si una Activity ya lo resuelve, como ocurre con el catálogo.
2. Si reutilizas una pantalla, añade el control a su XML, el texto a `strings.xml` y la acción en su Activity. Si necesitas una pantalla nueva, crea una Activity Java con su XML y regístrala en el manifiesto.
3. Si la acción utiliza datos personales, localiza la ruta que corresponde al UID. Haz la lectura en la pantalla que necesita los datos y contempla carga, resultado vacío y error.
4. Compila y ejecuta las pruebas desde la raíz. En Windows, usa `.\gradlew.bat assembleDebug --offline` y `.\gradlew.bat testDebugUnitTest --offline`. El modo sin conexión requiere tener ya descargadas las dependencias.
5. Con un dispositivo o emulador, ejecuta `.\gradlew.bat connectedDebugAndroidTest --offline`. La prueba instrumentada de origen comprueba el paquete. Para comprobar la integración real, inicia sesión y recorre **Entrenar → elegir una rutina con ejercicios**, **Crear rutina** y **Biblioteca de ejercicios**. En la biblioteca, prueba tanto volver con Atrás como seleccionar un ejercicio.
