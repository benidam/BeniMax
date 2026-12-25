package com.abencar.benimax;

import android.os.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.*;
import com.google.firebase.auth.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

// La relación y los permisos existen en el servidor; el modo solo cambia la interfaz.
public class EntrenadorActivity extends AppCompatActivity {
    private final ExecutorService hilo=Executors.newSingleThreadExecutor();
    private final Handler reloj=new Handler(Looper.getMainLooper());
    private LinearLayout contenido;
    private TextView titulo;
    private boolean entrenador, visible;
    private String uid, relacion;
    private int turno; private Map<String,Map<String,Object>> compartidasVisibles = new HashMap<>();
    private AlertDialog dialogo;
    private final FirebaseAuth.AuthStateListener authListener=auth->{if(!Objects.equals(uid,auth.getUid()))finish();};
    private final Runnable revisar=new Runnable(){public void run(){if(!visible)return;
        if(relacion!=null) verificarRelacion();
        reloj.postDelayed(this,8000);
    }};
    interface Trabajo<T>{T ejecutar(DatosEntrenador db)throws Exception;}
    interface Resultado<T>{void mostrar(T dato);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);uid=FirebaseAuth.getInstance().getUid();if(uid==null){finish();return;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_entrenador);
        contenido=findViewById(R.id.contenidoEntrenador);titulo=findViewById(R.id.tituloEntrenador);
        entrenador=getIntent().getBooleanExtra("entrenador",true);
        findViewById(R.id.volverEspacio).setOnClickListener(v->{if(relacion!=null){relacion=null;inicio();}else finish();});
        findViewById(R.id.actualizarEspacio).setOnClickListener(v->{if(relacion==null)inicio();else ficha(relacion);});
    }
    @Override protected void onStart(){super.onStart();if(uid==null)return;visible=true;FirebaseAuth.getInstance().addAuthStateListener(authListener);inicio();reloj.postDelayed(revisar,8000);}
    @Override protected void onStop(){visible=false;turno++;reloj.removeCallbacks(revisar);FirebaseAuth.getInstance().removeAuthStateListener(authListener);limpiar();super.onStop();}
    @Override protected void onDestroy(){hilo.shutdownNow();super.onDestroy();}
    private void limpiar(){if(dialogo!=null){dialogo.dismiss();dialogo=null;}if(contenido!=null)contenido.removeAllViews();compartidasVisibles.clear();}
    private <T> void hacer(Trabajo<T> tarea,Resultado<T> resultado){
        final int actual=turno;
        FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
        if(u==null||!uid.equals(u.getUid())){finish();return;}
        hilo.execute(()->{try{
            T dato=tarea.ejecutar(new DatosEntrenador(u));
            runOnUiThread(()->{if(visible&&actual==turno&&uid.equals(FirebaseAuth.getInstance().getUid()))resultado.mostrar(dato);});
        }catch(Exception e){runOnUiThread(()->{if(visible&&actual==turno){limpiar();texto("No se pudo confirmar el acceso. Comprueba la conexión o actualiza.");}});}});
    }
    private void texto(String t){TextView v=new TextView(this);v.setTextColor(getColor(R.color.ink));v.setTextSize(15);v.setPadding(0,12,0,12);v.setText(t);contenido.addView(v);}
    private void boton(String t,Runnable accion){
        androidx.appcompat.widget.AppCompatButton b=new androidx.appcompat.widget.AppCompatButton(this,null,androidx.appcompat.R.attr.buttonStyle);
        b.setText(t);b.setTextColor(getColor(R.color.lima));b.setBackgroundResource(R.drawable.bg_card);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,8,0,8);contenido.addView(b,p);b.setMinHeight(52);b.setOnClickListener(v->accion.run());
    }
    private void inicio(){
        turno++;relacion=null;limpiar();titulo.setText(entrenador?"Espacio entrenador":"Mi entrenador");
        texto(entrenador?"Gestiona tus clientes y comparte programas. No acredita una titulación profesional.":"Solo tú decides qué sesiones compartes. Peso, perfil y notas privadas no se comparten.");
        if(entrenador){boton("Crear invitación",this::invitar);boton("Crear rutina para un programa",()->startActivity(new Intent(this,CrearRutinaActivity.class)));boton("Explorar plantillas",()->startActivity(new Intent(this,ExplorarRutinasActivity.class)));}
        else boton("Introducir invitación",this::entradaCodigo);
        texto("Consultando vínculos…");
        hacer(db->db.consultar("","vinculos",entrenador?"entrenador":"cliente",uid,50),lista->{
            contenido.removeViewAt(contenido.getChildCount()-1);
            int n=0;for(DatosEntrenador.Doc d:lista)if(Boolean.TRUE.equals(d.datos.get("activo")))n++;
            texto((entrenador?"Clientes vinculados: ":"Entrenadores vinculados: ")+n+(lista.size()==50?" (primeros 50 vínculos)":""));
            for(DatosEntrenador.Doc d:lista)if(Boolean.TRUE.equals(d.datos.get("activo")))
                new TarjetaRutina(contenido,d.texto(entrenador?"nombreCliente":"nombreEntrenador"),"Vinculación activa",()->ficha(d.id));
            if(n==0)texto("Todavía no hay vínculos activos.");
        });
    }
    private String nombre(){
        FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
        String n=u==null?null:u.getDisplayName();return n==null||n.trim().isEmpty()?"Usuario BeniMax":n.trim().substring(0,Math.min(80,n.trim().length()));
    }
    private void invitar(){
        String codigo=DatosEntrenador.codigo(), n=nombre();
        hacer(db->{db.confirmar(db.crear("invitaciones/"+codigo,DatosEntrenador.mapa("entrenador",uid,"nombre",n,"estado","abierta"),"creada"));return codigo;},c->{
            dialogo=new AlertDialog.Builder(this).setTitle("Invitación privada · 24 horas").setMessage(c+"\n\nComparte este código solo con la persona destinataria. Se usa una vez.")
                .setPositiveButton("Copiar",(d,i)->{android.content.ClipboardManager portapapeles=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);portapapeles.setPrimaryClip(ClipData.newPlainText("Invitación BeniMax",c));})
                .setNeutralButton("Cancelar código",(d,i)->hacer(db->{db.confirmar(db.cambiar("invitaciones/"+c,"estado","cancelada"));return true;},ok->inicio()))
                .setNegativeButton("Cerrar",null).show();
        });
    }
    private void entradaCodigo(){
        EditText e=new EditText(this);e.setSingleLine(true);e.setHint("Código de 32 caracteres");
        dialogo=new AlertDialog.Builder(this).setTitle("Invitación").setView(e).setNegativeButton("Cancelar",null).setPositiveButton("Consultar",(d,i)->{
            String c=e.getText().toString().trim().toLowerCase(Locale.ROOT);
            if(!c.matches("[a-f0-9]{32}")){Toast.makeText(this,"Código no válido",Toast.LENGTH_SHORT).show();return;}
            hacer(db->db.leer("invitaciones/"+c),inv->confirmarInvitacion(c,inv));
        }).show();
    }
    private void confirmarInvitacion(String c,DatosEntrenador.Doc inv){
        String e=inv.texto("entrenador"), n=nombre();
        if(e.equals(uid))return;
        dialogo=new AlertDialog.Builder(this).setTitle("Vincular con "+inv.texto("nombre"))
            .setMessage("Se compartirán los nombres y los programas asignados. Las sesiones solo se comparten si las eliges expresamente. No se comparte el peso ni el perfil. Puedes revocar el acceso.")
            .setNegativeButton("Cerrar",null).setNeutralButton("Rechazar",(d,i)->hacer(db->{db.confirmar(db.cambiar("invitaciones/"+c,"estado","rechazada"));return true;},ok->inicio()))
            .setPositiveButton("Aceptar",(d,i)->hacer(db->{
                String id=e+"~"+uid;db.confirmar(db.crear("vinculos/"+id,DatosEntrenador.mapa("entrenador",e,"cliente",uid,"nombreEntrenador",inv.texto("nombre"),"nombreCliente",n,"codigo",c,"activo",true),null),
                db.cambiar("invitaciones/"+c,"estado","aceptada"));return id;
            },this::ficha)).show();
    }
    private void verificarRelacion(){
        final String id=relacion;
        hacer(db->{ DatosEntrenador.Doc v=db.leer("vinculos/"+id); if(!Boolean.TRUE.equals(v.datos.get("activo")))return null; return db.consultar("vinculos/"+id,"compartidas",null,null,50); },lista->{ if(lista==null){relacion=null;inicio();return;} Map<String,Map<String,Object>> ahora=new HashMap<>(); for(DatosEntrenador.Doc d:lista) ahora.put(d.id,d.datos); if(!ahora.equals(compartidasVisibles))ficha(id); });
    }
    private void ficha(String id){
        turno++;limpiar();relacion=id;titulo.setText("Vinculación");texto("Consultando datos autorizados…");
        hacer(db->{
            DatosEntrenador.Doc v=db.leer("vinculos/"+id);
            if(!Boolean.TRUE.equals(v.datos.get("activo")))throw new IllegalStateException();
            return Arrays.asList(v,db.consultar("vinculos/"+id,"propuestas",null,null,50),db.consultar("vinculos/"+id,"compartidas",null,null,50));
        },datos->{
            limpiar();DatosEntrenador.Doc v=(DatosEntrenador.Doc)datos.get(0);
            titulo.setText(v.texto(entrenador?"nombreCliente":"nombreEntrenador"));
            List<DatosEntrenador.Doc> propuestas=(List<DatosEntrenador.Doc>)datos.get(1),sesiones=(List<DatosEntrenador.Doc>)datos.get(2);
            compartidasVisibles.clear(); for(DatosEntrenador.Doc d:sesiones) compartidasVisibles.put(d.id,d.datos); int pendientes=0;for(DatosEntrenador.Doc p:propuestas)if(p.texto("estado").equals("pendiente"))pendientes++;
            LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);contenido.addView(panel);
            TarjetasMetricas.pintar(panel,"PROGRAMAS",String.valueOf(propuestas.size()),"POR REVISAR",String.valueOf(pendientes),"SESIONES COMPARTIDAS",String.valueOf(sesiones.size()));
            if(propuestas.size()==50||sesiones.size()==50)texto("Se muestran hasta 50 elementos por sección.");
            if(entrenador)boton("Asignar una de mis rutinas",()->asignar(id));else boton("Compartir una sesión",()->compartir(id));
            for(DatosEntrenador.Doc p:propuestas){
                Object plan=p.datos.get("plan");if(!(plan instanceof Map))continue;
                Map<?,?> m=(Map<?,?>)plan;
                new TarjetaRutina(contenido,String.valueOf(m.get("nombre")),p.texto("estado")+" · "+dia(p)+"\n"+p.texto("comentario"),()->verPropuesta(id,p));
            }
            texto("Entrenamientos compartidos voluntariamente");
            List<SesionGuardada> reales=new ArrayList<>();
            for(DatosEntrenador.Doc d:sesiones)try{
                SesionGuardada s=new SesionGuardada(d.id,v.texto("cliente"),(Map<String,Object>)d.datos.get("sesion"));reales.add(s);
                new TarjetaRutina(contenido,s.nombre,new java.text.SimpleDateFormat("dd/MM/yyyy",Locale.getDefault()).format(new Date(s.fin))+" · "+s.efectivas()+" series",()->verSesion(id,d,s));
            }catch(RuntimeException ignorado){}
            if(reales.isEmpty())texto("No hay entrenamientos compartidos.");
            else mostrarSeguimiento(reales);
            boton("Revocar vinculación",()->{
                dialogo=new AlertDialog.Builder(this).setTitle("Revocar acceso").setMessage("Se bloqueará el acceso a programas y sesiones compartidos. Las copias personales ya aceptadas se conservan.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Revocar",(d,i)->hacer(db->{db.confirmar(db.cambiar("vinculos/"+id,"activo",false));return true;},ok->inicio())).show();
            });
        });
    }
    // Las métricas se calculan únicamente a partir de sesiones elegidas por el cliente.
    private void mostrarSeguimiento(List<SesionGuardada> sesiones){
        double volumen=0;long duracion=0,ultima=0;
        Map<String,Double> marcas=new TreeMap<>();
        Map<String,Integer> frecuencia=new TreeMap<>();
        for(SesionGuardada s:sesiones){
            volumen+=s.volumen;duracion+=s.duracion;ultima=Math.max(ultima,s.fin);
            frecuencia.merge(s.nombre,1,Integer::sum);
            for(Map.Entry<String,Double> e:s.cargas.entrySet())marcas.merge(e.getKey(),e.getValue(),Math::max);
        }
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);contenido.addView(panel);
        TarjetasMetricas.pintar(panel,"VOLUMEN",Math.round(volumen)+" kg","TIEMPO",duracion/60000+" min","ÚLTIMA SESIÓN",new java.text.SimpleDateFormat("dd/MM/yy",Locale.getDefault()).format(new Date(ultima)));
        texto("Distribución por rutina compartida");
        for(Map.Entry<String,Integer> e:frecuencia.entrySet()) texto(e.getKey()+" · "+e.getValue()+" sesiones");
        if(!marcas.isEmpty()){
            texto("Mejores cargas entre las sesiones compartidas");
            for(Map.Entry<String,Double> e:marcas.entrySet()) texto(e.getKey()+" · "+String.format(Locale.getDefault(),"%.1f kg",e.getValue()));
        }
        texto("El seguimiento no incluye sesiones que el cliente no haya compartido.");
    }
    private String dia(DatosEntrenador.Doc p){int d=((Number)p.datos.get("dia")).intValue();return dias()[d];}
    private String[] dias(){return new String[]{"Lunes","Martes","Miércoles","Jueves","Viernes","Sábado","Domingo"};}
    private void asignar(String id){
        hacer(db->db.consultar("usuarios/"+uid,"rutinas",null,null,50),lista->{
            ArrayList<Rutina> planes=new ArrayList<>();for(DatosEntrenador.Doc d:lista)try{Rutina r=Rutina.leer(uid,d.id,d.datos);if(!r.archivada&&!r.pasos.isEmpty())planes.add(r);}catch(IllegalArgumentException ignorado){}
            if(planes.isEmpty()){texto("Crea una rutina primero.");return;}
            String[] nombres=new String[planes.size()];for(int i=0;i<nombres.length;i++)nombres[i]=planes.get(i).nombre;
            dialogo=new AlertDialog.Builder(this).setTitle("Selecciona una rutina").setItems(nombres,(d,i)->{Rutina r=planes.get(i);contenido.post(()->elegirDia(id,r));}).show();
        });
    }
    private void elegirDia(String id,Rutina r){
        dialogo=new AlertDialog.Builder(this).setTitle("Día del programa").setItems(dias(),(d,i)->contenido.post(()->indicar(id,r,i))).show();
    }
    private void indicar(String id,Rutina r,int dia){
        EditText e=new EditText(this);e.setHint("Indicaciones opcionales");e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});
        dialogo=new AlertDialog.Builder(this).setTitle("Asignar "+r.nombre).setView(e).setNegativeButton("Cancelar",null).setPositiveButton("Enviar versión",(d,i)->{
            String comentario=e.getText().toString();String propuesta=DatosEntrenador.codigo();
            hacer(db->{db.confirmar(db.crear("vinculos/"+id+"/propuestas/"+propuesta,DatosEntrenador.mapa("plan",r.datosPlan(),"dia",(long)dia,"comentario",comentario,"estado","pendiente"),null));return true;},ok->ficha(id));
        }).show();
    }
    private void verPropuesta(String id,DatosEntrenador.Doc p){
        Rutina r;try{r=Rutina.leer(uid,p.id,(Map<String,Object>)p.datos.get("plan"));}catch(Exception e){texto("Programa inválido.");return;}
        StringBuilder t=new StringBuilder(dia(p)+"\n"+p.texto("comentario")+"\n");
        for(Rutina.Paso paso:r.pasos)t.append("\n").append(paso.nombre).append(" · ").append(paso.series).append(" series · ").append(paso.repeticiones).append(" · ").append(paso.descanso).append(" s descanso");
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(r.nombre).setMessage(t).setNegativeButton("Cerrar",null);
        if(!entrenador&&p.texto("estado").equals("pendiente")){
            b.setNeutralButton("Rechazar",(d,i)->hacer(db->{db.confirmar(db.cambiar("vinculos/"+id+"/propuestas/"+p.id,"estado","rechazada"));return true;},ok->ficha(id)));
            b.setPositiveButton("Aceptar copia",(d,i)->{
                Map<String,Object> plan=r.datosPlan();plan.put("archivada",false);plan.put("origenPropuesta",id+"/"+p.id);
                hacer(db->{db.confirmar(db.crear("usuarios/"+uid+"/rutinas/"+p.id,plan,"fecha"),db.cambiar("vinculos/"+id+"/propuestas/"+p.id,"estado","aceptada"));return true;},ok->{
                    ficha(id);Toast.makeText(this,"Rutina guardada. Puedes elegirla en tu planificador.",Toast.LENGTH_LONG).show();
                });
            });
        }
        dialogo=b.show();
    }
    private void compartir(String id){
        hacer(db->db.consultar("usuarios/"+uid,"sesiones",null,null,21),lista->{
            if(lista.isEmpty()){texto("No hay sesiones disponibles.");return;}
            String[] nombres=new String[lista.size()];for(int i=0;i<nombres.length;i++)nombres[i]=lista.get(i).texto("nombreRutina")+" · "+new Date(Long.parseLong(lista.get(i).texto("finMs")));
            dialogo=new AlertDialog.Builder(this).setTitle("Selecciona una sesión para compartir").setItems(nombres,(d,i)->contenido.post(()->observacion(id,lista.get(i)))).show();
        });
    }
    private void observacion(String id,DatosEntrenador.Doc s){
        EditText e=new EditText(this);e.setHint("Observación opcional");e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});
        dialogo=new AlertDialog.Builder(this).setTitle("Compartir la sesión completa").setMessage("El entrenador podrá leer las series, las cargas, repeticiones y fecha, más tu observación.").setView(e).setNegativeButton("Cancelar",null)
            .setPositiveButton("Compartir",(d,i)->hacer(db->{db.confirmar(db.crear("vinculos/"+id+"/compartidas/"+s.id,DatosEntrenador.mapa("sesion",s.datos,"observacion",e.getText().toString()),null));return true;},ok->ficha(id))).show();
    }
    private void verSesion(String id,DatosEntrenador.Doc d,SesionGuardada s){
        StringBuilder t=new StringBuilder(d.texto("observacion"));
        for(SesionGuardada.Serie serie:s.series)t.append("\n").append(serie.ejercicio).append(" · ").append(TipoSerie.detalle(serie.tipo,serie.peso,serie.reps,serie.segundos,serie.rir));
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(s.nombre).setMessage(t).setNegativeButton("Cerrar",null);
        if(!entrenador)b.setPositiveButton("Dejar de compartir",(x,i)->hacer(db->{db.eliminar("vinculos/"+id+"/compartidas/"+d.id);return true;},ok->ficha(id)));
        dialogo=b.show();
    }
}
