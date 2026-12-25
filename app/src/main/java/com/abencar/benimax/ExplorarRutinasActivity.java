package com.abencar.benimax;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.*;

public class ExplorarRutinasActivity extends AppCompatActivity {
    private final Map<String, EjercicioCatalogo> catalogo = new HashMap<>();
    private final ImagenesEjercicio imagenes = new ImagenesEjercicio();
    private LinearLayout filas;
    private String uid;

    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) { finish(); return; }
        setContentView(R.layout.activity_explorar_rutinas);
        filas = findViewById(R.id.programas);
        EditText buscar = findViewById(R.id.filtroProgramas);
        buscar.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){ pintar(s.toString()); }
            public void afterTextChanged(android.text.Editable e){}
        });
        pintar("");
        CatalogoEjercicios.cargar((lista, cache, error)->{
            if (isDestroyed() || !uid.equals(FirebaseAuth.getInstance().getUid())) return;
            for (EjercicioCatalogo e:lista) catalogo.put(e.nombre,e);
            pintar(buscar.getText().toString());
        });
    }

    private void pintar(String consulta) {
        filas.removeAllViews();
        String filtro = EjercicioCatalogo.normalizar(consulta);
        for (ProgramasRutinas.Programa p:ProgramasRutinas.todos())
            if (EjercicioCatalogo.normalizar(p.nombre+" "+p.detalle).contains(filtro))
                new TarjetaRutina(filas,p.nombre,p.detalle,()->dias(p));
        if (filas.getChildCount()==0) {
            TextView t=new TextView(this); t.setText("Sin programas para ese filtro"); filas.addView(t);
        }
    }

    private void dias(ProgramasRutinas.Programa p) {
        String[] dias=new String[p.dias.length];
        for(int i=0;i<dias.length;i++) dias[i]="Día "+(i+1)+" · "+p.dias[i].length+" ejercicios";
        new MaterialAlertDialogBuilder(this).setTitle(p.nombre).setItems(dias,(d,i)->ficha(p,i)).show();
    }

    private void ficha(ProgramasRutinas.Programa p,int dia) {
        Rutina r=p.preparar(uid,dia);
        ScrollView scroll=new ScrollView(this);
        LinearLayout lista=new LinearLayout(this); lista.setOrientation(LinearLayout.VERTICAL); lista.setPadding(16,12,16,12); scroll.addView(lista);
        boolean completa=true;
        for(Rutina.Paso paso:r.pasos) {
            EjercicioCatalogo e=catalogo.get(paso.nombre);
            if(e==null) completa=false;
            TarjetaRutina tarjeta=new TarjetaRutina(lista,paso.nombre,TarjetaRutina.objetivo(getResources(),paso),()->{
                if(e!=null) startActivity(new Intent(this,BibliotecaActivity.class).putExtra("fichaPlantilla",e.id));
            });
            tarjeta.miniatura(imagenes,e);
        }
        androidx.appcompat.app.AlertDialog dialogo=new MaterialAlertDialogBuilder(this).setTitle(r.nombre)
            .setView(scroll).setNegativeButton("Cerrar",null).setPositiveButton("Añadir a mis rutinas",(d,i)->{
                if(uid.equals(FirebaseAuth.getInstance().getUid())) startActivity(new Intent(this,CrearRutinaActivity.class).putExtra(Rutina.EXTRA,r));
            }).show();
        dialogo.getButton(-1).setEnabled(completa);
        if(!completa) Toast.makeText(this,"Catálogo no disponible o ejercicio ausente",Toast.LENGTH_LONG).show();
    }

    @Override protected void onDestroy(){imagenes.cerrar();super.onDestroy();}
}
