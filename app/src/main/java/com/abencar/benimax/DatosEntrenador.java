package com.abencar.benimax;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseUser;
import com.google.android.gms.tasks.Tasks;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

// El espacio profesional consulta el servidor directamente: nunca guarda datos ajenos en la caché de Firestore.
final class DatosEntrenador {
    final String uid, raiz, url, token;
    DatosEntrenador(FirebaseUser usuario) throws Exception {
        uid = usuario.getUid();
        raiz = "projects/" + FirebaseApp.getInstance().getOptions().getProjectId() + "/databases/(default)/documents";
        url = "https://firestore.googleapis.com/v1/" + raiz;
        token = Tasks.await(usuario.getIdToken(false), 15, TimeUnit.SECONDS).getToken();
    }
    static String codigo() { return UUID.randomUUID().toString().replace("-", ""); }
    static Map<String,Object> mapa(Object... pares) {
        Map<String,Object> m = new LinkedHashMap<>();
        for(int i=0;i<pares.length;i+=2) m.put((String)pares[i],pares[i+1]);
        return m;
    }
    private Object pedir(String metodo,String ruta,Object cuerpo) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(url+ruta).openConnection();
        c.setRequestMethod(metodo); c.setConnectTimeout(12000); c.setReadTimeout(12000);
        c.setUseCaches(false); c.setRequestProperty("Cache-Control","no-cache, no-store");
        c.setRequestProperty("Authorization","Bearer "+token);
        try {
            if(cuerpo!=null) {
                c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
                try(OutputStream out=c.getOutputStream()){out.write(cuerpo.toString().getBytes(StandardCharsets.UTF_8));}
            }
            if(c.getResponseCode()/100!=2) throw new IOException("Operación denegada o no disponible ("+c.getResponseCode()+")");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[4096];int n;
                while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>4000000)throw new IOException("Respuesta demasiado grande");}
                return new JSONTokener(out.toString("UTF-8")).nextValue();
            }
        }finally{c.disconnect();}
    }
    private static JSONObject valor(Object v) throws JSONException {
        JSONObject o=new JSONObject();
        if(v instanceof Map)o.put("mapValue",new JSONObject().put("fields",campos((Map<?,?>)v)));
        else if(v instanceof List){JSONArray a=new JSONArray();for(Object x:(List<?>)v)a.put(valor(x));o.put("arrayValue",new JSONObject().put("values",a));}
        else if(v instanceof Boolean)o.put("booleanValue",v);
        else if(v instanceof Float||v instanceof Double)o.put("doubleValue",v);
        else if(v instanceof Number)o.put("integerValue",v.toString());
        else if(v instanceof String)o.put("stringValue",v);
        else throw new JSONException("Tipo no admitido");
        return o;
    }
    private static JSONObject campos(Map<?,?> m)throws JSONException {
        JSONObject r=new JSONObject();for(Map.Entry<?,?> e:m.entrySet())r.put((String)e.getKey(),valor(e.getValue()));return r;
    }
    private static Map<String,Object> decCampos(JSONObject f)throws JSONException {
        Map<String,Object> m=new LinkedHashMap<>();if(f==null)return m;
        Iterator<String> k=f.keys();while(k.hasNext()){String s=k.next();m.put(s,dec(f.getJSONObject(s)));}return m;
    }
    private static Object dec(JSONObject v)throws JSONException {
        if(v.has("integerValue"))return Long.parseLong(v.getString("integerValue"));
        if(v.has("doubleValue"))return v.getDouble("doubleValue");
        if(v.has("booleanValue"))return v.getBoolean("booleanValue");
        if(v.has("stringValue"))return v.getString("stringValue");
        if(v.has("mapValue"))return decCampos(v.getJSONObject("mapValue").optJSONObject("fields"));
        if(v.has("arrayValue")){List<Object> l=new ArrayList<>();JSONArray a=v.getJSONObject("arrayValue").optJSONArray("values");if(a!=null)for(int i=0;i<a.length();i++)l.add(dec(a.getJSONObject(i)));return l;}
        if(v.has("timestampValue"))return v.getString("timestampValue");
        return null;
    }
    static final class Doc {
        final String id; final Map<String,Object> datos;
        Doc(JSONObject d)throws JSONException{String n=d.getString("name");id=n.substring(n.lastIndexOf('/')+1);datos=decCampos(d.optJSONObject("fields"));}
        String texto(String k){Object v=datos.get(k);return v==null?"":v.toString();}
    }
    Doc leer(String ruta)throws Exception{return new Doc((JSONObject)pedir("GET","/"+ruta,null));}
    List<Doc> consultar(String padre,String coleccion,String campo,String valor,int limite)throws Exception {
        JSONObject q=new JSONObject().put("from",new JSONArray().put(new JSONObject().put("collectionId",coleccion))).put("limit",limite);
        if(campo!=null) q.put("where",new JSONObject().put("fieldFilter",new JSONObject().put("field",new JSONObject().put("fieldPath",campo)).put("op","EQUAL").put("value",valor(valor))));
        JSONArray a=(JSONArray)pedir("POST",(padre.isEmpty()?"":"/"+padre)+":runQuery",new JSONObject().put("structuredQuery",q));
        List<Doc> l=new ArrayList<>();for(int i=0;i<a.length();i++){JSONObject d=a.getJSONObject(i).optJSONObject("document");if(d!=null)l.add(new Doc(d));}return l;
    }
    JSONObject crear(String ruta,Map<String,Object> datos,String fecha)throws Exception{
        JSONObject w=new JSONObject().put("update",new JSONObject().put("name",raiz+"/"+ruta).put("fields",campos(datos)))
                .put("currentDocument",new JSONObject().put("exists",false));
        if(fecha!=null)w.put("updateTransforms",new JSONArray().put(new JSONObject().put("fieldPath",fecha).put("setToServerValue","REQUEST_TIME")));
        return w;
    }
    JSONObject cambiar(String ruta,String campo,Object valor)throws Exception{
        return new JSONObject().put("update",new JSONObject().put("name",raiz+"/"+ruta).put("fields",campos(mapa(campo,valor))))
                .put("updateMask",new JSONObject().put("fieldPaths",new JSONArray().put(campo))).put("currentDocument",new JSONObject().put("exists",true));
    }
    void confirmar(JSONObject... cambios)throws Exception{
        JSONArray a=new JSONArray();for(JSONObject c:cambios)a.put(c);
        pedir("POST",":commit",new JSONObject().put("writes",a));
    }
    void eliminar(String ruta)throws Exception{confirmar(new JSONObject().put("delete",raiz+"/"+ruta));}
}
