# BeniMax · Cierre de la fase 4

> Revisión histórica. Los permisos integrados y sus pruebas están documentados en la [verificación de Firestore](VERIFICACION_FIRESTORE.md).

**14 de diciembre de 2026 · Pendiente de revisión.** [Reglas completas propuestas](firestore.fase4.propuesta.rules). Ninguna publicación. El archivo activo de la configuración local sigue siendo `firestore.rules`. No se ha consultado ni modificado el conjunto de reglas desplegado.

## 1. Alcance de los permisos

La propuesta copia las reglas locales y añade solo el bloque de [sesiones](PROPUESTA_SESIONES.md). El [peso corporal](PROPUESTA_PESOS.md) sigue pendiente de una decisión aparte. La función `esTitular` exige autenticación y que la cuenta coincida con el UID de la ruta.

| Ruta | Permisos | Quién y para qué |
|---|---|---|
| `catalogo_ejercicios/{ejercicioId}` | `get`, `list` | Cualquier usuario autenticado puede leer una ficha o consultar el catálogo. |
| `usuarios/{uid}/rutinas/{rutinaId}` | `list`, `create` | Solo el titular puede consultar su lista y crear rutinas. Una lectura individual mediante referencia no está autorizada. |
| `usuarios/{uid}/rutinas/{rutinaId}/series/{serieId}` | `create` | Solo el titular puede crear una serie. Se mantiene la ausencia de permisos de lectura, modificación y borrado. |
| `usuarios/{uid}/sesiones/{sesionId}` | `get` | El titular puede consultar un ID concreto, incluso para averiguar si todavía no existe. |
| Misma ruta de sesiones | `list` | Solo el titular, con límite de hasta 21 por consulta. La app muestra 20 y usa el documento adicional para decidir si hay otra página. |
| Misma ruta de sesiones | `create` | Solo el titular. El UID interno debe coincidir con la ruta. Se exigen siete campos, tiempos coherentes y una lista de series con al menos un elemento. |

No se autoriza actualizar ni borrar sesiones. El límite de 21 afecta a cada consulta, no al total del historial. La regla no exige una ordenación concreta. La app ordena por `finMs` descendente y utiliza el último documento mostrado como cursor.

### Límites detectados

- Las reglas comprueban que `series` sea una lista no vacía, pero no validan cada elemento. Un cliente que enviase una fila incorrecta podría dejar su propio historial sin estadísticas porque la app descarta la página y limpia la lista ante un registro inválido.
- El nombre de rutina solo se comprueba por longitud en las reglas. Un texto de espacios pasa esa condición y el lector Java lo rechaza. Los tiempos dependen del dispositivo y las reglas no certifican que el usuario haya hecho los ejercicios.
- El bloque original de series comprueba el titular de la ruta, pero no la existencia de la rutina madre. Tampoco se exige que una sesión se corresponda con una rutina todavía existente. No se han endurecido los permisos heredados.
- Antes de publicar hay que contrastar esta versión con las reglas que estén desplegadas en ese momento. Un permiso más amplio en otro bloque coincidente puede conceder acceso adicional.

## 2. Cierre, desconexión y reintentos

| Situación | Comportamiento revisado |
|---|---|
| Serie todavía pendiente | El botón de cierre queda desactivado. Se puede esperar o confirmar la salida sin historial. La escritura de la serie es independiente. |
| Sin series confirmadas | No se crea una sesión vacía. |
| Cierre confirmado | `Entrenamiento.cerrar()` conserva el UUID y fija la fecha de fin solo la primera vez. `RegistroSeries.finalizar()` evita un segundo envío mientras se está procesando el anterior. |
| Fallo antes de grabar | La transacción requiere conexión. Al recibir un error se permite reintentar desde el resumen. No se anuncia un resultado satisfactorio sin confirmación. |
| Respuesta perdida tras guardar | Al reintentar se consulta el mismo documento. Si el contenido coincide, se reconoce como guardado sin escribir. Con datos distintos se informa del conflicto y se mantiene el original. |
| Salida o cierre forzoso | No existe una cola persistente de cierres. Si se pierde el estado antes de recibir confirmación, puede quedar una sesión sin registrar o un guardado sin confirmar en la interfaz. Comprobar el historial al recuperar la conexión. |
| Última serie sin respuesta al morir el proceso | La app no puede leer la serie individual con los permisos actuales. Si ya se había creado, repetir el mismo `set` sería una actualización no autorizada. Este caso requiere una prueba específica. |

La protección frente a duplicados cubre el mismo UUID. Una nueva ejecución genera otro ID. Las reglas permiten que un titular envíe contenido idéntico bajo dos IDs diferentes. No hay deduplicación global por fecha, rutina o contenido.

## 3. Futura gestión de rutinas

| Acción | Permiso que requiere sobre el documento de rutina |
|---|---|
| Mostrar la lista o crear una rutina | Ya existen `list` y `create`. |
| Abrir la ficha actualizada por ID o consultar la versión antes de editar | `get` para el titular. Se puede mostrar una ficha con los datos ya cargados sin lectura adicional. |
| Renombrar, añadir, reordenar o quitar un ejercicio | `update` para el titular. El campo `ejercicios` es una lista dentro de la rutina. No hace falta borrar documentos del catálogo. |
| Archivar o restaurar | `update` restringido también al futuro campo de archivo. Adaptar listas y recuentos en la aplicación. |
| Borrar definitivamente la rutina | `delete` para el titular, solo si se aprueba el borrado físico. No elimina las subcolecciones. |

Recomendación para la fase de edición: limitar los cambios con `request.resource.data.diff(resource.data).affectedKeys().hasOnly(['nombre', 'ejercicios'])`, comprobar tipos, nombre y lista no vacíos y mantener la fecha original. Si se aprueba el archivado, añadir el campo expresamente y validar su tipo. El borrado físico requiere decidir antes qué hacer con las series antiguas. No conceder acceso de borrado a sesiones por eliminar una rutina.

## 4. Plan de pruebas de privacidad y recuperación

**Preparado, sin ejecutar contra Firebase.** Usar inicialmente el emulador de Firestore en un proyecto de prueba aislado, con las reglas candidatas cargadas explícitamente. No usar credenciales de administración para las operaciones que se evalúan. Los clientes deben ir autenticados como A o B, o sin autenticar. No utilizar cuentas personales ni datos de producción.

Crear dos identidades de prueba con UID distintos. Para cada prueba de acceso cruzado intentar tanto A sobre B como B sobre A, utilizando el cliente de prueba directamente, aunque la interfaz no permita introducir una ruta ajena. Comprobar lecturas de servidor, no solo el contenido de la pantalla.

Documento sintético válido para A en el emulador, sustituyendo `UID_A` por el UID de prueba. Usar enteros de 64 bits en los tiempos y enteros para posición, repeticiones y RIR. El peso es decimal.

```json
{
  "uid": "UID_A",
  "rutinaId": "rutina-prueba",
  "nombreRutina": "Prueba de cierre",
  "inicioMs": 1700000000000,
  "finMs": 1700000060000,
  "duracionMs": 60000,
  "series": [
    {"posicion": 0, "ejercicio": "Remo", "peso": 12.5, "reps": 8, "rir": 2}
  ]
}
```

| Caso | Operación | Resultado esperado |
|---|---|---|
| P01 | A consulta un ID propio inexistente antes de crearlo | Lectura autorizada, documento inexistente. |
| P02 | A crea el ejemplo, lo lee y consulta su historial con límite 21 | Un único documento con los siete campos. |
| P03 | B intenta leer el documento de A, otro ID inexistente de A y listar con límite 21 | Denegación en los tres casos. Una lista vacía por sí sola no acredita privacidad. |
| P04 | B intenta crear bajo A usando primero UID A y después UID B | Ambas operaciones denegadas. |
| P05 | A intenta crear bajo A con el UID interno de B | Denegado. |
| P06 | Cliente sin sesión intenta leer, listar, crear, modificar o borrar | Todo denegado. |
| P07 | A y B intentan modificar o borrar la sesión de A | Denegado incluso al titular. Confirmar que el documento original se conserva. |
| P08 | A consulta con límites 1, 20, 21, 22 y sin límite | Admitir los tres primeros y denegar los dos restantes. |
| P09 | Enviar una sesión sin campo, con uno adicional, tiempo negativo, fin anterior al inicio, duración incoherente o lista vacía | Denegar cada variante usando un ID nuevo. |
| P10 | Consultar 22 sesiones sintéticas, varias con la misma hora de fin | Primera página con 20 y segunda con 2. Verificar los 22 IDs sin repeticiones. |
| P11 | Cambiar de A a B con el detalle abierto y regresar con Atrás, también sin conexión | B no ve contenido de A. La consulta de B solo devuelve datos propios cuando recupera conexión. |
| P12 | Repetir consultas del catálogo y operaciones de rutinas y series propias y ajenas | Conservar la matriz anterior. Comprobar que no se permiten edición ni borrado de rutinas. |
| P13 | Interrumpir la red después de confirmar la serie y antes del cierre | El cierre falla sin éxito ficticio. Recuperar la red y reintentar con el mismo ID. Debe haber un documento. |
| P14 | Simular respuesta perdida dejando previamente el mismo ID y contenido en el servidor | Reintento satisfactorio, mismo documento y misma fecha de actualización. |
| P15 | Precargar el mismo ID con contenido diferente | Se indica conflicto y el original permanece intacto. |
| P16 | Doble toque, giro y dos cierres concurrentes del mismo ID | Un documento por ID. Verificar la duración original y que ninguna serie se duplica. |
| P17 | Desconectar con la última serie pendiente, cerrar el proceso y volver | Revisar el estado de la serie y el cierre. Documentar si falta confirmación. No dar por resuelto este caso sin reproducirlo. |
| P18 | En el emulador, probar una lista con una fila inválida y un nombre de espacios | Documentar la brecha entre las validaciones de las reglas y el lector. Usar un conjunto de datos desechable separado. |

Guardar para cada caso el UID de prueba, el ID de sesión, la operación, el resultado previsto y obtenido, el código de error y el recuento final. Evitar credenciales y datos reales en el informe. Si falla un aislamiento entre cuentas, detener la publicación.

## 5. Evidencias y referencias

Revisión de `Entrenamiento.java`, `EntrenamientoActivity.java`, `RegistroSeries.java`, `SesionGuardada.java`, `HistorialSesiones.java` y las operaciones del resto de pantallas. Se ejecutó `.\gradlew.bat testDebugUnitTest --offline --rerun-tasks` con 28 pruebas correctas. Las pruebas locales verifican la estabilidad del contenido y de la duración, no los permisos ni la transacción real.

Documentación oficial de Firebase: [reglas por ruta](https://firebase.google.com/docs/firestore/security/rules-structure), [límites de consulta](https://firebase.google.com/docs/firestore/security/rules-query), [transacciones](https://firebase.google.com/docs/firestore/manage-data/transactions), [campos y validación](https://firebase.google.com/docs/firestore/security/rules-fields) y [borrado de subcolecciones](https://firebase.google.com/docs/firestore/manage-data/delete-data).
