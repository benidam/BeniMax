package com.abencar.benimax;

import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import androidx.appcompat.app.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.firebase.auth.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class ConfiguracionActivity extends AppCompatActivity {
    private String uid;
    private final ActivityResultLauncher<String[]> archivo=registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{if(uri!=null)leer(uri);});
    @Override public void onCreate(Bundle b){
        super.onCreate(b);FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();if(u==null){finish();return;}uid=u.getUid();
        setContentView(R.layout.activity_configuracion);
        ((TextView)findViewById(R.id.cuentaActual)).setText(u.getEmail());
        findViewById(R.id.volverConfig).setOnClickListener(v->finish());
        findViewById(R.id.notificacionesConfig).setOnClickListener(v->startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())));
        findViewById(R.id.instagramConfig).setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.instagram.com/benimax.app/")));}catch(ActivityNotFoundException e){mensaje("No hay navegador disponible");}});
        findViewById(R.id.importarConfig).setOnClickListener(v->archivo.launch(new String[]{"application/json","text/plain","application/octet-stream"}));
        findViewById(R.id.salirConfig).setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Cerrar sesión").setMessage("Tus rutinas y sesiones guardadas se conservan.").setNegativeButton("Cancelar",null).setPositiveButton("Cerrar sesión",(d,i)->{
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(this,LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));finish();
        }).show());
    }
    private void leer(Uri uri){
        if(!uid.equals(FirebaseAuth.getInstance().getUid()))return;
        try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            if(in==null)throw new IOException();byte[] buffer=new byte[4096];int n;
            while((n=in.read(buffer))!=-1){out.write(buffer,0,n);if(out.size()>500000)throw new IOException();}
            List<ImportarRutinas.Entrada> lista=ImportarRutinas.leer(out.toString("UTF-8"),uid);
            StringBuilder t=new StringBuilder("Se guardarán nuevas rutinas, nunca sesiones históricas. Se mantienen los datos originales de cada serie; el objetivo de repeticiones del plan se toma de la primera serie y el descanso inicial es 120 s, editable.\n");
            for(ImportarRutinas.Entrada e:lista)t.append("\n").append(e.rutina.nombre).append(" · ").append(e.rutina.pasos.size()).append(" ejercicios");
            new AlertDialog.Builder(this).setTitle("Revisar importación").setMessage(t).setNegativeButton("Cancelar",null).setPositiveButton("Importar",(d,i)->{
                if(!uid.equals(FirebaseAuth.getInstance().getUid()))return;
                ImportarRutinas.guardar(uid,lista).addOnCompleteListener(this,task->mensaje(task.isSuccessful()?task.getResult()+" rutinas nuevas guardadas. Las ya importadas se conservan.":"No se confirmó la importación. Puedes reintentar sin duplicar."));
            }).show();
        }catch(Exception e){mensaje("Archivo no válido. Usa un JSON de rutinas BeniMax versión 1.");}
    }
    private void mensaje(String m){Toast.makeText(this,m,Toast.LENGTH_LONG).show();}
}
