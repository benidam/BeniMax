import json, base64, time, urllib.request as req, urllib.error as err
import uuid
from collections import Counter
project = "demo-benimax"
db = 'projects/'+project+'/databases/(default)'
host = 'http://127.0.0.1:18666'
root = db + '/documents'
suffix=uuid.uuid4().hex[:8]
a='cuentaA'+suffix
b='cuentaB'+suffix
anonymous=None
passed=Counter()
prefix='usuarios/'+a
rut=prefix+'/rutinas/r1'
serie=rut+'/series/s1'
ses=prefix+'/sesiones/h1'
peso=prefix+'/pesos/p1'
cat='catalogo_ejercicios/e1'
def token(uid):
    # Identidades ficticias para el emulador local de Firebase, proyecto demo.
    now=int(time.time())
    def b64(data):
        return base64.urlsafe_b64encode(json.dumps(data).encode()).decode().rstrip('=')
    return b64({'alg':'none','typ':'JWT'})+'.'+b64({'aud':project,'iss':'https://securetoken.google.com/'+project,'exp':now+3600,'iat':now,'auth_time':now,'sub':uid,'user_id':uid,'firebase':{'sign_in_provider':'custom','identities':{}}})+'.'
def field(x):
    if isinstance(x,bool):return {'booleanValue':x}
    if isinstance(x,str):return {'stringValue':x}
    if isinstance(x,int):return {'integerValue':str(x)}
    if isinstance(x,float):return {'doubleValue':x}
    if isinstance(x,list):return {'arrayValue':{'values':[field(i) for i in x]}}
    if isinstance(x,dict):return {'mapValue':{'fields':fields(x)}}
    raise ValueError(x)
def fields(d):return {k:field(v) for k,v in d.items()}
def call(title,uid,method,path,body=None,expect=200):
    fullpath=host+'/v1/'+root+path
    headers={'Content-Type':'application/json'}
    if uid:headers['Authorization']='Bearer '+token(uid)
    r=req.Request(fullpath, None if body is None else json.dumps(body).encode(),headers,method=method)
    try:
        with req.urlopen(r,timeout=12) as res:
            status=res.status
            obj=json.load(res)
    except err.HTTPError as error:
        status=error.code
        obj=json.load(error)
    if status==403: assert obj['error']['status']=='PERMISSION_DENIED'
    if status!=expect:
        print("FALLO",title,status,"esperado",expect,str(obj)[:450])
        raise AssertionError(title)
    passed[status]+=1
    print('OK',status,title)
    return obj
def get(title,u,path,status=200):return call(title,u,'GET','/'+path,expect=status)
def delete(u,path):call('Eliminar '+path,u,'DELETE','/'+path,expect=403)
def save(title,u,path,data,status=200,stamp=False,patch=False,transaction=None):
    item={'update':{'name':root+'/'+path,'fields':fields(data)}}
    if patch:item.update({'updateMask':{'fieldPaths':list(data)},'currentDocument':{'exists':True}})
    if stamp:item['updateTransforms']=[{'fieldPath':'fecha','setToServerValue':'REQUEST_TIME'}]
    payload={'writes':[item]}
    if transaction:payload['transaction']=transaction
    return call(title,u,'POST',':commit',payload,status)
def query(title,u,path,limit=None,order=None,status=200,exact=None):
    parent,_,coll=path.rpartition('/')
    q={'from':[{'collectionId':coll}]}
    if limit:q['limit']=limit
    if order:q['orderBy']=[{'field':{'fieldPath':order},'direction':'DESCENDING'}]
    if exact:q['where']={'fieldFilter':{'field':{'fieldPath':'__name__'},'op':'EQUAL','value':{'referenceValue':root+'/'+path+'/'+exact}}}
    return call(title,u,'POST',('/'+parent if parent else '')+':runQuery',{'structuredQuery':q},status)
assert host=="http://127.0.0.1:18666" and project=="demo-benimax"
req.install_opener(req.build_opener(req.ProxyHandler({})))
seed=req.Request(host+'/v1/'+root+'/'+cat,json.dumps({'fields':fields({'nombre':'Prueba local'})}).encode(),{'Authorization':'Bearer owner','Content-Type':'application/json'},method='PATCH')
with req.urlopen(seed) as r:assert r.status==200
collection=prefix+'/favoritos_ejercicios'
fav=collection+'/e1'
assert get("Catalogo minimo",a,cat)['fields']==fields({'nombre':'Prueba local'})
query('Catalogo autenticado',b,'catalogo_ejercicios')
query('Catalogo anonimo',None,'catalogo_ejercicios',status=403)
save('Catalogo inmutable',a,cat,{'nombre':'Cambio'},403)
save('Sin fecha',a,fav,{},403)
save('Fecha manual',a,fav,{'fecha':1},403)
save('Campos extra',a,fav,{'otro':True},403,True)
save('No existe',a,collection+'/e2',{},403,True)
save('Favorito de A',a,fav,{},stamp=True)
def lista(t,u,path):
    return [v['document']['name'] for v in query(t,u,path) if 'document' in v]
assert lista('Lista de A',a,collection)==[root+'/'+fav]
assert lista('Lectura posterior de A',a,collection)==[root+'/'+fav]
save('Duplicado',a,fav,{},403,True)
for u in [b,anonymous]:
    query('Lista ajena '+str(u),u,collection,status=403)
    get('Lectura ajena',u,fav,403)
    delete(u,fav)
call('Desmarcar A',a,'DELETE','/'+fav)
assert lista('Desmarcado persiste',a,collection)==[]
for u in [b,anonymous]: save('Alta ajena',u,fav,{},403,True)
save('Alta de B',b,'usuarios/'+b+'/favoritos_ejercicios/e1',{},stamp=True)
assert lista('A no ve B',a,collection)==[]
assert get('Catalogo intacto',b,cat)['fields']==fields({'nombre':'Prueba local'})
print('TOTAL',sum(passed.values()),passed)
plan={'nombre':'Prueba','ejercicios':['Plancha'],'objetivos':[{'series':2,'tipo':'tiempo','segundos':30,'descanso':75}]}
save('Alta',a,rut,plan)
plan['objetivos'][0]['descanso']=45
save('Editar pausa',a,rut,plan,patch=True)
assert get('Recuperar pausa',a,rut)['fields']==fields(plan)
fila={'ejercicio':'Plancha','tipo':'tiempo','segundos':30,'Serie':1}
save('Serie por tiempo',a,serie,fila)
save('Duplicado serie',a,serie,fila,403)
session={'uid':a,'nombreRutina':'Prueba','rutinaId':'r1','inicioMs':1000,'finMs':31000,'duracionMs':30000,'series':[dict(fila,posicion=0)]}
save('Sesion',a,ses,session)
save('Duplicado sesion',a,ses,session,403)
assert get('Mismos datos',a,ses)['fields']==fields(session)
query('Pagina 21',a,prefix+'/sesiones',21,'finMs')
query('Limite 22',a,prefix+'/sesiones',22,'finMs',403)
for u in [b,None]:
    get('Privacidad sesion',u,ses,403)
    get('Privacidad rutina',u,rut,403)
    save('Proteccion rutina',u,rut,plan,403,patch=True)
    save('Proteccion serie',u,serie+'2',fila,403)
    query('Privacidad historial',u,prefix+'/sesiones',21,'finMs',403)
    query('Privacidad pesos',u,prefix+'/pesos',31,'fecha',403)
    delete(u,ses)
delete(a,ses)
delete(a,rut)
print('TOTAL FINAL',sum(passed.values()),passed)
for value in [72500,73250]: save('Peso gramos valido',a,peso+str(value),{'pesoGramos':value},stamp=True)
for value in [0,-5,1000000,72.5]: save('Peso invalido',a,peso+str(value),{'pesoGramos':value},403,True)
query('Peso propietario',a,prefix+'/pesos',31,'fecha')
query('Peso limite incorrecto',a,prefix+'/pesos',32,'fecha',403)
for u in [b,None]:
    save('Peso no propietario',u,peso,{'pesoGramos':72500},403,True)
    query('Peso privado',u,prefix+'/pesos',31,'fecha',403)
for index,f in enumerate([{'ejercicio':'Press','peso':40,'reps':10,'Serie':1,'calentamiento':True},{'ejercicio':'Flexiones','tipo':'libre','reps':10,'Serie':2},{'ejercicio':'Plancha','tipo':'tiempo','segundos':30,'Serie':3}]):
    save('Serie fase 9',a,serie+'f'+str(index),f)
    session2=dict(session,series=[dict(f,posicion=0)])
    save('Sesion fase 9',a,ses+'f'+str(index),session2)
    save('Reintento mismo ID',a,ses+'f'+str(index),session2,403)
    assert get('Instantanea inalterada',a,ses+'f'+str(index))['fields']==fields(session2)
print('TOTAL FASE 9',sum(passed.values()),passed)
