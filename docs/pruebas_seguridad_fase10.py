from pruebas_seguridad_fase9 import *
from datetime import datetime, timezone, timedelta
c='cuentaC'+suffix
code=uuid.uuid4().hex; inv='invitaciones/'+code
v='vinculos/'+a+'~'+b
def write(path,data,patch=False,stamp=False):
    w={'update':{'name':root+'/'+path,'fields':fields(data)}}
    if patch:w.update({'updateMask':{'fieldPaths':list(data)},'currentDocument':{'exists':True}})
    if stamp:w['updateTransforms']=[{'fieldPath':'creada','setToServerValue':'REQUEST_TIME'}]
    return w
def commit(title,u,w,status=200):return call(title,u,'POST',':commit',{'writes':w},status)
def nueva(codigo):
    commit('Crear invitacion',a,[write('invitaciones/'+codigo,{'entrenador':a,'nombre':'Coach','estado':'abierta'},stamp=True)])
def link(codigo,cliente=b):
    return {'entrenador':a,'cliente':cliente,'nombreEntrenador':'Coach','nombreCliente':'Cliente','activo':True,'codigo':codigo}
def accept(codigo,uid=b,status=200):
    commit('Aceptacion atomica '+str(uid),uid,[write('invitaciones/'+codigo,{'estado':'aceptada'},True),write('vinculos/'+a+'~'+uid,link(codigo,uid))],status)
nueva(code)
get('Invitacion anonima',None,inv,403)
query('Enumerar invitaciones',b,'invitaciones',status=403)
get('Cliente conoce codigo',b,inv)
commit('Aceptar sin vinculo',b,[write(inv,{'estado':'aceptada'},True)],403)
commit('Entrenador no se atribuye cliente',a,[write(v,link(code))],403)
commit('Cliente sin consumir invitacion',b,[write(v,link(code))],403)
accept(code)
accept(code,c,403)
get('Codigo consumido',b,inv,403)
get('Entrenador vinculado',a,v)
get('Cliente vinculado',b,v)
get('Ajeno no ve vinculo',c,v,403)
get('Anonimo no ve vinculo',None,v,403)
query('Listado indiscriminado',a,'vinculos',50,status=403)
get('Entrenador no lee rutinas privadas',a,'usuarios/'+b+'/rutinas/r1',403)
code2=uuid.uuid4().hex;nueva(code2)
commit('Rechazar invitacion',c,[write('invitaciones/'+code2,{'estado':'rechazada'},True)])
accept(code2,c,403)
expired=uuid.uuid4().hex
payload={'fields':fields({'entrenador':a,'nombre':'Coach','estado':'abierta'})}
payload['fields']['creada']={'timestampValue':(datetime.now(timezone.utc)-timedelta(days=2)).isoformat()}
seed=req.Request(host+'/v1/'+root+'/invitaciones/'+expired,json.dumps(payload).encode(),{'Authorization':'Bearer owner','Content-Type':'application/json'},method='PATCH')
with req.urlopen(seed) as r:assert r.status==200
get('Caducidad',b,'invitaciones/'+expired,403)
accept(expired,c,403)
p=uuid.uuid4().hex; prop=v+'/propuestas/'+p
plan={'nombre':'Plan','ejercicios':['Plancha'],'objetivos':[{'series':2,'tipo':'tiempo','segundos':30,'descanso':75}]}
payload={'plan':plan,'dia':0,'comentario':'Prueba','estado':'pendiente'}
save('Asignar plan',a,prop,payload)
get('Cliente lee propuesta',b,prop)
get('Ajeno no lee propuesta',c,prop,403)
save('Cliente no asigna',b,v+'/propuestas/'+uuid.uuid4().hex,payload,403)
save('Cliente no altera plan',b,prop,{'plan':dict(plan,nombre='Cambio')},403,patch=True)
save('Aceptar sin copia',b,prop,{'estado':'aceptada'},403,patch=True)
copy=dict(plan,origenPropuesta=a+'~'+b+'/'+p)
commit('Aceptar con copia',b,[write(prop,{'estado':'aceptada'},True),write('usuarios/'+b+'/rutinas/'+p,copy)])
get('Copia privada',b,'usuarios/'+b+'/rutinas/'+p)
get('Coach no ve copia',a,'usuarios/'+b+'/rutinas/'+p,403)
session={'uid':b,'nombreRutina':'Prueba','rutinaId':'r1','inicioMs':1000,'finMs':31000,'duracionMs':30000,'series':[{'ejercicio':'Plancha','tipo':'tiempo','segundos':30,'Serie':1,'posicion':0}]}
sp='usuarios/'+b+'/sesiones/h1'; shared=v+'/compartidas/h1'
save('Sesion privada',b,sp,session)
get('Coach no puede leer original',a,sp,403)
save('Coach no puede compartir',a,shared,{'sesion':session,'observacion':''},403)
save('Cliente no puede falsificar',b,shared,{'sesion':dict(session,duracionMs=99),'observacion':''},403)
save('Cliente comparte voluntariamente',b,shared,{'sesion':session,'observacion':'Prueba'})
get('Coach ve solo copia compartida',a,shared)
get('Ajeno no ve compartida',c,shared,403)
save('Coach no modifica sesion',a,sp,{'duracionMs':2},403,patch=True)
call('Cliente retira copia',b,'DELETE','/'+shared)
get('Coach ya no lee retirada',a,shared,404)
save('Compartir otra vez',b,shared,{'sesion':session,'observacion':''})
save('Revocar vinculo',b,v,{'activo':False},patch=True)
get('Revocado no lee compartida',a,shared,403)
get('Revocado no lee propuesta',a,prop,403)
save('No reactivar',a,v,{'activo':True},403,patch=True)
get('Original intacto',b,sp)
print('TOTAL ACUMULADO',sum(passed.values()),passed)

