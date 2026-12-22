package com.abencar.benimax;

import java.util.*;
import org.json.*;
import java.security.MessageDigest;
import com.google.firebase.firestore.*;
import com.google.android.gms.tasks.Task;

final class ImportarRutinas {
    static final class Entrada {
        final Rutina rutina; final String origen; final List<Object> detalle;
        Entrada(Rutina r,String o,List<Object> d){rutina=r;origen=o;detalle=d;}
    }
    static List<Entrada> leer(String texto,String uid)throws Exception {
        JSONObject raiz=new JSONObject(texto);if(raiz.getInt("version")!=1)throw new IllegalArgumentException();
        JSONArray a=raiz.getJSONArray("rutinas");if(a.length()<1||a.length()>50)throw new IllegalArgumentException();
        List<Entrada> lista=new ArrayList<>();Set<String> ids=new HashSet<>();
        for(int i=0;i<a.length();i++){
            JSONObject o=a.getJSONObject(i);String externo=o.getString("id"),nombre=o.getString("nombre").trim();
            if(nombre.isEmpty()||nombre.length()>120||externo.isEmpty()||externo.length()>200||!ids.add(externo))throw new IllegalArgumentException();
            byte[] hash=MessageDigest.getInstance("SHA-256").digest((raiz.optString("origen","archivo")+":"+externo).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder id=new StringBuilder("import_");for(byte b:hash)id.append(String.format(Locale.ROOT,"%02x",b&255));
            Rutina r=new Rutina(uid,id.toString(),false);r.nombre=nombre;
            JSONArray ej=o.getJSONArray("ejercicios");if(ej.length()<1||ej.length()>50)throw new IllegalArgumentException();
            List<Object> detalle=new ArrayList<>();
            for(int j=0;j<ej.length();j++){
                JSONObject p=ej.getJSONObject(j);String n=p.getString("nombre").trim();JSONArray series=p.getJSONArray("series");
                if(n.isEmpty()||n.length()>160||series.length()<1||series.length()>99)throw new IllegalArgumentException();
                String tipo=p.getString("tipo");if(!tipo.equals("libre")&&!tipo.equals("carga"))throw new IllegalArgumentException();
                List<Object> originales=new ArrayList<>();
                for(int k=0;k<series.length();k++){
                    JSONObject s=series.getJSONObject(k);int reps=s.getInt("reps");if(reps<1||reps>99999)throw new IllegalArgumentException();
                    Map<String,Object> d=DatosEntrenador.mapa("reps",(long)reps);
                    if(s.has("kg")){double kg=s.getDouble("kg");if(!Double.isFinite(kg)||kg<0||kg>2000)throw new IllegalArgumentException();d.put("kg",kg);}
                    if(s.has("lbs"))d.put("lbs",s.getDouble("lbs"));
                    if(s.has("marcaOrigen"))d.put("marcaOrigen",s.getString("marcaOrigen"));
                    originales.add(d);
                }
                r.pasos.add(new Rutina.Paso(n,series.length(),String.valueOf(series.getJSONObject(0).getInt("reps")),120,tipo.equals("libre")?TipoSerie.LIBRE:TipoSerie.CARGA));
                detalle.add(DatosEntrenador.mapa("nombre",n,"series",originales));
            }
            lista.add(new Entrada(r,raiz.optString("origen","archivo")+":"+externo,detalle));
        }
        return lista;
    }
    static Task<Integer> guardar(String uid,List<Entrada> lista) {
        FirebaseFirestore db=FirebaseFirestore.getInstance();
        return db.runTransaction(t->{
            List<DocumentReference> nuevas=new ArrayList<>();List<Entrada> pendientes=new ArrayList<>();
            for(Entrada e:lista){
                if(!uid.equals(e.rutina.uid))throw new IllegalArgumentException();
                DocumentReference ref=db.collection("usuarios").document(uid).collection("rutinas").document(e.rutina.id);
                if(!t.get(ref).exists()){nuevas.add(ref);pendientes.add(e);}
            }
            for(int i=0;i<nuevas.size();i++){
                Entrada e=pendientes.get(i);Map<String,Object> datos=e.rutina.datosPlan();
                datos.put("fecha",FieldValue.serverTimestamp());datos.put("archivada",false);
                datos.put("origenImportacion",e.origen);datos.put("seriesOrigen",e.detalle);
                t.set(nuevas.get(i),datos);
            }
            return nuevas.size();
        });
    }
}
