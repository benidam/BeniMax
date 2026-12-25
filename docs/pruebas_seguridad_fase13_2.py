from pruebas_seguridad_fase12 import *

# El proceso administrativo congela al titular antes del borrado persistente.
pendiente = 'borrados_cuenta/' + a
save('El titular no puede crear el estado administrativo', a, pendiente, {'estado': 'pendiente'}, 403)
datos = {'fields': fields({'estado': 'pendiente'})}
r = req.Request(host + '/v1/' + root + '/' + pendiente, json.dumps(datos).encode(),
                {'Authorization': 'Bearer owner', 'Content-Type': 'application/json'}, method='PATCH')
with req.urlopen(r) as respuesta:
    assert respuesta.status == 200
get('El titular puede comprobar el estado de su solicitud', a, pendiente)
get('La solicitud es privada', b, pendiente, 403)
query('No hay un listado de solicitudes', a, 'borrados_cuenta', status=403)
get('Una identidad congelada no puede consultar sus rutinas', a, rut, 403)
save('Una identidad congelada no puede crear series nuevas', a, rut + '/series/nueva', fila, 403)
save('Una identidad congelada no puede crear rutinas nuevas', a, prefix + '/rutinas/nueva', plan, 403)
get('El catálogo sigue abierto a una cuenta activa', b, cat)
print('TOTAL FASE 13.2', sum(passed.values()), passed)
