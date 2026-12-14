# BeniMax · Propuesta de permisos de sesiones

**Propuesta histórica.** La versión integrada está en [firestore.rules](../firestore.rules). Consulta la [verificación de Firestore](VERIFICACION_FIRESTORE.md) para conocer las pruebas posteriores.

## Permisos que necesita la app

La ruta es `usuarios/{uid}/sesiones/{sesionId}`. El ID de sesión es el UUID generado al comenzar el entrenamiento. Cada cuenta consulta su historial por fecha de cierre y el guardado se realiza en una transacción.

| Permiso | Motivo |
|---|---|
| `get` | Comprobar si el mismo cierre ya llegó al servidor antes de reintentar. |
| `list` | Consultar las sesiones del titular por páginas de 20 más un documento para detectar si hay otra página. |
| `create` | Crear la sesión una vez. |

El fragmento no concede permisos de edición ni borrado. Se propone añadirlo al mismo nivel que el bloque de rutinas, dentro de `match /databases/{database}/documents`. Reutiliza `esTitular(uid)`, que comprueba la autenticación y la coincidencia del UID. El acceso a las series y el catálogo se mantiene como estaba.

```javascript
match /usuarios/{uid}/sesiones/{sesionId} {
  function sesionValida() {
    let d = request.resource.data;
    let campos = ['uid', 'rutinaId', 'nombreRutina', 'inicioMs', 'finMs', 'duracionMs', 'series'];
    return d.keys().hasAll(campos) && d.keys().hasOnly(campos)
      && d.uid == uid
      && d.rutinaId is string && d.rutinaId.size() > 0
      && d.nombreRutina is string && d.nombreRutina.size() > 0
      && d.inicioMs is int && d.inicioMs > 0
      && d.finMs is int && d.finMs >= d.inicioMs
      && d.duracionMs is int && d.duracionMs == d.finMs - d.inicioMs
      && d.series is list && d.series.size() > 0;
  }

  allow get: if esTitular(uid);
  allow list: if esTitular(uid) && request.query.limit <= 21;
  allow create: if esTitular(uid) && sesionValida();
}
```

## Alcance y límites

- Verificar las reglas desplegadas completas antes de cualquier cambio. Una coincidencia más amplia que autorice el acceso también se aplica. La [propuesta de peso corporal](PROPUESTA_PESOS.md) es independiente.
- La regla comprueba los campos superiores y que la lista tenga elementos. Firestore no ofrece una validación genérica de cada miembro de una lista de longitud variable. La aplicación valida los valores al leer. Estas estadísticas sirven para seguimiento personal y no acreditan resultados ante terceros.
- Las fechas son milisegundos de época del dispositivo. La regla comprueba la coherencia de los tiempos. No certifica la hora del teléfono ni comprueba cada serie contra la ruta anterior.
- Cada sesión ocupa un documento. El límite de Firestore es 1 MiB por documento. Si el guardado falla, la aplicación mantiene el resumen para reintentar o salir. Las series que ya se confirmaron permanecen en la ruta anterior.

## Pruebas que faltan en un entorno autorizado

1. Confirmar que A puede leer su propia ruta, incluido un identificador inexistente, y crear una sesión válida. Repetir el cierre y comprobar que el número de documentos no aumenta.
2. Verificar que B y una petición anónima no pueden leer, listar ni crear sesiones de A.
3. Probar UID incorrecto, campos adicionales, lista vacía, tiempos incoherentes, actualización y borrado. Todos deben denegarse.
4. Consultar con el límite de 21, probar una consulta sin límite y otra de 22, y comprobar el cursor entre fechas iguales. Solo la primera debe autorizarse.
5. Probar fallos de red durante la transacción y repetir el cierre al recuperar la conexión. Verificar también los accesos existentes de catálogo, rutinas y series.

## Documentación de Firebase

[Reglas y subcolecciones](https://firebase.google.com/docs/firestore/security/rules-structure) · [Validación de campos](https://firebase.google.com/docs/firestore/security/rules-fields) · [Transacciones](https://firebase.google.com/docs/firestore/manage-data/transactions) · [Límites](https://firebase.google.com/docs/firestore/quotas)
