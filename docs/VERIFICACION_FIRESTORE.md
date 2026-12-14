# BeniMax · Verificación de Firestore

14 de diciembre de 2026 · Proyecto `benimax` · Base de datos `(default)`

El archivo de referencia es [firestore.rules](../firestore.rules), seleccionado por [firebase.json](../firebase.json). Los informes y las propuestas de las fases 3, 4 y 5 describen el estado anterior a esta integración. No se deben publicar por separado.

## Publicación comprobada

Se compararon las reglas activas del 2 de diciembre con el archivo local anterior. Coincidían los permisos del catálogo, rutinas y series. La consola de Firebase registró la nueva publicación a las **10:17 del 14 de diciembre**. Tras recargar la consola se comprobó que la versión activa contenía el mismo código que la versión probada, normalizando espacios y saltos de línea.

En producción se hicieron cuatro lecturas anónimas de identificadores ficticios en catálogo, rutinas, sesiones y pesos. Todas devolvieron `403 PERMISSION_DENIED`. No se crearon cuentas, documentos ni registros de prueba en producción. Las comprobaciones con identidades distintas, las escrituras y las pruebas de borrado se realizaron únicamente en el emulador.

## Alcance de las reglas

| Ruta | Permisos |
|---|---|
| `catalogo_ejercicios/{id}` | Las cuentas autenticadas pueden consultar y listar. El catálogo no admite escrituras del cliente. |
| `usuarios/{uid}/rutinas/{id}` | El titular puede listar, crear, consultar y actualizar. Editar el plan y cambiar su estado de archivo son operaciones separadas. |
| `usuarios/{uid}/rutinas/{id}/series/{idSerie}` | Se mantiene la creación de series del titular. |
| `usuarios/{uid}/sesiones/{id}` | El titular puede crear una sesión, consultar su ID y listar hasta 21 por petición. Una vez creada, la app no puede modificarla ni borrarla. |
| `usuarios/{uid}/pesos/{id}` | El titular puede listar hasta 31 mediciones por petición y registrar entre 1 y 999999 gramos enteros con fecha del servidor. |

La propiedad se determina mediante el UID autenticado y la ruta. Al editar una rutina, la lista de campos permitidos protege su fecha y cualquier campo de propiedad. Las rutinas anteriores sin `archivada` se consideran activas. La aplicación comprueba cada objetivo y cada serie al leerlos. Las reglas verifican la estructura general de las listas, sin validar individualmente todos sus elementos. Se conservaron los permisos de alta de rutinas y series que ya tenía el titular.

## Pruebas de integración

Se utilizó el emulador oficial de Cloud Firestore 1.19.8 en la dirección local de bucle invertido con el proyecto ficticio `demo-benimax`. Se simularon dos identidades y peticiones sin autenticar. Todos los datos de las pruebas se crearon en el emulador. Las peticiones se enviaron a la API de Firestore con las reglas cargadas desde el archivo del proyecto.

| Prueba | Resultado |
|---|---|
| Compilación Android de depuración y del APK de pruebas | Correcta |
| Pruebas unitarias de Android | 36 correctas, sin omisiones |
| Pruebas instrumentadas en móvil con copia independiente, autenticación y almacenamiento simulados | 5 correctas. Copia y paquete de pruebas retirados |
| Peticiones de la batería final al emulador | 141 respuestas esperadas. Hubo 32 éxitos, 108 denegaciones de permiso y una lectura autorizada de una ficha inexistente, que devolvió 404 |
| Android Lint | Pendiente. Faltan dependencias en la caché y Gradle no pudo resolverlas por red |

### Casos cubiertos en el emulador

- **Catálogo y privacidad.** Lecturas autenticadas, rechazo de escrituras, acceso cruzado entre cuentas, acceso anónimo y rutas privadas sin permiso.
- **Rutinas.** Creación con y sin los campos nuevos, lectura individual, listado, búsqueda por ID, edición en transacción, reordenación, archivo, restauración y conservación de la fecha. Rechazo de campos extra, UID, fecha, formatos incorrectos, cambios simultáneos de archivo y contenido, edición de archivadas y borrado físico.
- **Sesiones y series.** Alta de serie, rechazo de sobrescritura, lectura en transacción antes y después del cierre, comprobación del reintento sobre el mismo identificador, conservación de una sola sesión y de sus valores tras editar y archivar la rutina. Rechazo de campos ausentes, UID ajeno, tiempos incoherentes, nombre vacío y listas de series vacías.
- **Peso corporal.** Alta con fecha del servidor y rechazo de fecha manual, campos extra, tipos incorrectos, gramos fuera de rango y cambios de una medición anterior.
- **Paginación.** Dos páginas con 32 mediciones y 22 sesiones, incluidos empates en las fechas de peso. Se recuperaron todos los documentos una sola vez. Las consultas sin límite o con un límite superior al de la aplicación se rechazaron. En la primera ejecución del emulador una consulta sin límite devolvió un error interno. Tras exigir un límite entero explícito, se obtuvo la denegación esperada.

Las pruebas permiten valorar el control de acceso y la navegación con datos aislados. No cubren la autenticación real desde el móvil, la latencia en producción ni una desconexión física durante la confirmación de una escritura.
