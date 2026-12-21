# BeniMax · Informe de la fase 6

## Alcance

Se amplió la biblioteca independiente existente en Java y XML. Se conservaron el acceso del Dashboard, el selector del editor y el modelo que diferencia planes e historial. No se modificaron el catálogo, las reglas vigentes ni la configuración de Firebase. No se realizaron operaciones Git.

## Auditoría previa

- `CatalogoEjercicios.cargar` consulta `catalogo_ejercicios` sin filtros de servidor. Lee el ID y los datos de cada documento, omite nombres vacíos y advierte si los datos proceden de la caché. Crear rutina toma los nombres de esa misma lectura.
- El lector original admitía `nombre`, `grupoMuscular`, `musculos`, `equipamiento`, `ejecucion`, `imagenUrl`, `videoUrl` y `youtubeUrl`. Que el lector los admita no acredita que estén rellenos en producción.
- La consulta de solo lectura al servidor sin sesión recibió HTTP 403. No se dispuso de una sesión autenticada del catálogo ni de una exportación. **Cantidad real de ejercicios con foto, vídeo o ambos sin verificar.** No se encontraron medios de ejercicios incluidos en los recursos locales revisados.
- El proyecto tenía Firebase Auth y Firestore, y un bucket configurado. Faltaba el SDK de Storage. Se incorporó `firebase-storage:22.0.2` para resolver rutas del proyecto con la sesión Firebase y obtener fotos limitadas en tamaño. No se añadió otra biblioteca de imágenes ni una API de YouTube.

## Uso

1. **Biblioteca.** La búsqueda ignora tildes y mayúsculas. Los filtros se forman a partir de los grupos y equipos presentes. Las tarjetas conservan la proporción de las imágenes y muestran la mancuerna si no hay una foto utilizable. El contador de recursos indica referencias válidas en el catálogo completo, sin validar remotos uno por uno.
2. **Ficha.** Mantiene la navegación anterior con dos vistas dentro de la misma actividad. Admite descripción, músculos secundarios, instrucciones, consejos y errores. Omite campos vacíos. Un ejercicio con solo nombre sigue funcionando.
3. **Vídeo.** La opción propia se ofrece primero. Se usa el reproductor Android bajo demanda, con controles, aviso de error y cierre al salir. YouTube se abre por enlace normalizado en la aplicación disponible o navegador. Cuando no hay fuentes válidas aparece «Demostración próximamente».
4. **Favoritos.** El corazón de tarjeta y ficha comparte las marcas del usuario. La sección Favoritos respeta búsqueda y filtros. La escucha distingue datos locales, cambios pendientes y errores. El usuario puede seguir navegando sin el permiso de favoritos. El acceso desde otros dispositivos requiere la misma cuenta y las reglas de Firestore aprobadas.
5. **Añadir a rutina.** Abre Mis rutinas en modo selección con planes activos o una rutina nueva. Se añade una aparición al borrador del editor, inicialmente con tres series y repeticiones sin definir, igual que desde el selector anterior. Se pueden modificar los objetivos antes de guardar. La restauración del borrador evita repetir la incorporación al girar el móvil. El historial conserva sus datos.

## Verificación

| Comprobación | Resultado |
|---|---|
| Emulador de Firestore 1.19.8, proyecto local demo-benimax | 25 de 25 respuestas esperadas, 10 permitidas y 15 denegadas. Dos UID simulados y acceso anónimo. |
| Favoritos en el emulador | Alta, nueva consulta, baja y consulta vacía. Se rechazaron duplicados, fechas incorrectas, campos extra, ejercicios inexistentes y acceso ajeno. |
| Catálogo en el emulador | Lectura autenticada de un documento de prueba con solo nombre. Escritura y lectura anónima rechazadas. La baja de la marca no cambió el documento. |
| Compilación y pruebas Java | El propietario confirmó `BUILD SUCCESSFUL` al ejecutar `.\gradlew.bat assembleDebug test assembleDebugAndroidTest --offline` en su PowerShell. Se añadieron seis casos sobre el catálogo, enlaces, rutas y objetivos. No se revisó el XML de resultados ni se verificó el número ejecutado. La tarea de AndroidTest solo compila las pruebas instrumentadas. |
| Android y servicios reales | Sin dispositivo disponible durante la comprobación. Pendiente verificar navegación, reproducción de ambos orígenes, carga de fotos y persistencia entre dos dispositivos. No se probó Storage ni se hicieron escrituras en producción. |

El primer intento sin conexión encontró un bloqueo de R.jar y la sesión de Windows se desconectó durante el reintento. Tras la reconexión, Windows impidió iniciar PowerShell en el entorno aislado y la política automática rechazó ejecutar Gradle fuera de él. El resultado final de Gradle procede de la ejecución que confirmó el propietario.

El ensayo local integró el fragmento de favoritos en una copia temporal de las reglas. Las peticiones se hicieron contra el emulador por HTTP. No acreditan la navegación de la aplicación ni la autenticación real. La propuesta de Storage queda por contrastar con sus reglas desplegadas y probar en entorno de ensayo.

## Comprobaciones pendientes en un entorno de prueba

| Acción | Resultado esperado |
|---|---|
| Abrir un documento con solo `nombre` | Tarjeta y ficha accesibles, mancuerna y «Demostración próximamente». |
| Buscar un nombre sin tildes y combinar grupo y equipo | Solo coinciden los ejercicios correctos. Al limpiar se recupera el catálogo. |
| Pasar de una ficha completa a otra mínima | No se arrastran campos, foto ni botones de la ficha anterior. |
| Abrir un ejercicio con las dos fuentes y después otro con solo YouTube | El primero ofrece vídeo propio y alternativa. El segundo solo permite abrir YouTube. |
| Probar un archivo de Storage inaccesible | La foto conserva la mancuerna. El vídeo informa del error y permite volver a la ficha. |
| Marcar desde una tarjeta, cerrar sesión y abrir con la misma cuenta en otro dispositivo | Aparece en Favoritos tras sincronizar. Al quitar desde la ficha se actualizan ambos dispositivos. |
| Cambiar de cuenta y comprobar acceso sin permiso | No aparecen marcas ajenas. El catálogo sigue siendo consultable con sesión válida. |
| Añadir a una rutina antigua y a una nueva, cambiar objetivos, girar y guardar | Solo se incorpora una vez por selección, con los objetivos elegidos. Las archivadas no son seleccionables. |
| Volver a Entrenar y al historial | Los objetivos nuevos afectan al plan futuro y las sesiones anteriores conservan sus registros. |

## Archivos

| Grupo | Archivos |
|---|---|
| Java nuevos en `app/src/main/java/com/abencar/benimax/` | `FavoritosEjercicios.java`, `VideoEjercicio.java` |
| Java modificados en ese paquete | `BibliotecaActivity.java`, `EjercicioCatalogo.java`, `ImagenesEjercicio.java`, `MisRutinasActivity.java`, `CrearRutinaActivity.java`, `Rutina.java` |
| Recursos nuevos en `app/src/main/res/` | `layout/video_ejercicio.xml`, `drawable/ic_favorito.xml`, `drawable/ic_favorito_vacio.xml` |
| Recursos modificados en esa carpeta | `layout/activity_biblioteca.xml`, `layout/ficha_ejercicio.xml`, `layout/item_biblioteca.xml`, `values/biblioteca.xml` |
| Dependencias modificadas | `app/build.gradle`, `gradle/libs.versions.toml` |
| Pruebas modificadas en `app/src/test/java/com/abencar/benimax/` | `EjercicioCatalogoTest.java`, `RutinaTest.java` |
| Documentos nuevos en `docs/` | [Guía](GUIA_BIBLIOTECA.md), [propuesta Firestore](firestore.favoritos.propuesta.rules), [propuesta Storage](storage.biblioteca.propuesta.rules), `INFORME_FASE_6.md` |

## Actualización del 14 de diciembre de 2026 · Opción A

Se publicó el permiso de favoritos en la base predeterminada de Firestore del proyecto `benimax`. La consola marcó la versión activa a las 16:34. Tras recargar, el texto coincidió con el preparado y, al excluir el bloque nuevo y normalizar espacios, con la versión anterior de las 10:17. Se actualizó `firestore.rules` y se conservó la copia previa en `docs/respaldo-firestore-benimax-20261214-1017.rules`. Esta actualización sustituye el estado inicial de publicación indicado al comienzo del informe y en la guía.

Las 25 comprobaciones corresponden al emulador previo. No se repitieron porque Windows bloqueó PowerShell. No se hicieron escrituras de prueba en producción. Falta validar los favoritos con la aplicación autenticada. Se mantiene YouTube y se aplaza Storage, sin cambiar la facturación.

La ruta `usuarios/{uid}/favoritos_ejercicios/{ejercicioId}` es independiente de sesiones, series, pesos y rutinas. La regla publicada autoriza listar las marcas propias, crear una marca con fecha de servidor si el ejercicio existe y eliminar únicamente la marca propia. No se concede edición ni borrado del catálogo.

Para archivos propios se propone lectura individual autenticada en `catalogo_ejercicios/{ejercicioId}/{archivo}` de Storage. Los enlaces de descarga con token pueden compartirse. Usa únicamente material adecuado para el catálogo. La guía recoge formatos, rutas y comprobaciones de alta. Los dos fragmentos son independientes y no reemplazan las reglas completas.
