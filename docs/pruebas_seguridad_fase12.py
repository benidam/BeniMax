from pruebas_seguridad_fase10 import *


def marcar_tiempo(path, data, campo_tiempo):
    item = write(path, data)
    item['updateTransforms'] = [{'fieldPath': campo_tiempo, 'setToServerValue': 'REQUEST_TIME'}]
    return item


id_ejercicio = 'per_' + str(uuid.uuid4())
ejercicio = 'usuarios/' + a + '/ejercicios_personales/' + id_ejercicio
ejemplo = {
    'nombre': 'Remo de prueba', 'grupoMuscular': 'Espalda', 'equipamiento': 'Polea',
    'instrucciones': 'Tira del agarre hacia el abdomen.',
    'youtubeUrl': 'https://www.youtube.com/watch?v=lJoozxC0Rns',
}
save('No crear ejercicio bajo otra cuenta', b, ejercicio, ejemplo, 403)
save('No adjuntar campos privados arbitrarios', a, ejercicio, dict(ejemplo, correo='prueba'), 403)
save('No adjuntar un enlace distinto al vídeo', a, ejercicio, dict(ejemplo, youtubeUrl='https://example.com'), 403)
save('Crear ejercicio personal', a, ejercicio, ejemplo)
get('Leer ejercicio propio', a, ejercicio)
get('Ejercicio privado frente a otra cuenta', b, ejercicio, 403)
query('Lista de ejercicios propios', a, 'usuarios/' + a + '/ejercicios_personales')
query('Lista de ejercicios ajenos denegada', b, 'usuarios/' + a + '/ejercicios_personales', status=403)
save('Favorito de ejercicio personal', a, 'usuarios/' + a + '/favoritos_ejercicios/' + id_ejercicio, {}, stamp=True)
save('No referenciar el ejercicio privado ajeno', b, 'usuarios/' + b + '/favoritos_ejercicios/' + id_ejercicio, {}, 403, True)

codigo = uuid.uuid4().hex
ruta_codigo = 'codigos_amigos/' + codigo
datos_codigo = {'uid': b, 'nombre': 'Beni de prueba'}
commit('No suplantar al dueño del código', a, [marcar_tiempo(ruta_codigo, datos_codigo, 'creado')], 403)
commit('Generar código de amistad', b, [marcar_tiempo(ruta_codigo, datos_codigo, 'creado')])
get('El código exige una cuenta', None, ruta_codigo, 403)
get('Buscar a alguien mediante su código', a, ruta_codigo)
query('No hay directorio enumerable de códigos', a, 'codigos_amigos', 50, status=403)

ruta = 'amistades/' + '~'.join(sorted((a, b)))
solicitud = {
    'origen': a, 'destino': b, 'nombreOrigen': 'Amigo de prueba', 'nombreDestino': datos_codigo['nombre'],
    'codigo': codigo, 'estado': 'pendiente',
}
commit('El solicitante no se concede aceptación', a,
       [marcar_tiempo(ruta, dict(solicitud, estado='aceptada'), 'creada')], 403)
commit('Enviar solicitud por código válido', a, [marcar_tiempo(ruta, solicitud, 'creada')])
commit('No sobrescribir solicitudes', a, [marcar_tiempo(ruta, solicitud, 'creada')], 403)
get('El destinatario recibe la solicitud', b, ruta)
get('Un tercero no accede a la amistad', c, ruta, 403)
get('Solicitante no accede a rutinas del destinatario', a, 'usuarios/' + b + '/rutinas/r1', 403)
save('Solicitante no puede aceptar', a, ruta, {'estado': 'aceptada'}, 403, patch=True)
save('Destinatario no puede cambiar la identidad del enlace', b, ruta,
     {'estado': 'aceptada', 'origen': c}, 403, patch=True)
save('El destinatario acepta', b, ruta, {'estado': 'aceptada'}, patch=True)
get('El solicitante ve la aceptación', a, ruta)
query('No es posible enumerar amistades ajenas', a, 'amistades', 50, status=403)

def lista_amigos(uid, campo, valor, esperado=200):
    consulta = {'from': [{'collectionId': 'amistades'}], 'limit': 50,
                'where': {'fieldFilter': {'field': {'fieldPath': campo},
                                          'op': 'EQUAL', 'value': {'stringValue': valor}}}}
    return call('Consulta de amistades por ' + campo, uid, 'POST', ':runQuery',
                {'structuredQuery': consulta}, esperado)

assert lista_amigos(b, 'destino', b)[0]['document']['name'] == root + '/' + ruta
assert lista_amigos(a, 'origen', a)[0]['document']['name'] == root + '/' + ruta
lista_amigos(c, 'destino', b, 403)
call('Solo participantes retiran amistad', c, 'DELETE', '/' + ruta, expect=403)
call('Participante puede retirar su amistad', a, 'DELETE', '/' + ruta)
print('TOTAL FASE 12', sum(passed.values()), passed)
