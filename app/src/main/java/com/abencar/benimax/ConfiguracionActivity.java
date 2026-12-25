package com.abencar.benimax;

import android.Manifest;
import android.content.*;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.activity.OnBackPressedCallback;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class ConfiguracionActivity extends AppCompatActivity {
    static final String AVISOS_DESCANSO = "ajustesAvisosDescanso";
    private String uid;
    private OperacionesCuenta operaciones;
    private VistaCuenta vista;
    private final ActivityResultLauncher<String> permisoAvisos = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), concedido -> mostrarPermisosDescanso());
    private final ActivityResultLauncher<String[]> archivo=registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{if(uri!=null)leer(uri);});
    @Override public void onCreate(Bundle b){
        super.onCreate(b);FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();if(u==null){finish();return;}uid=u.getUid();
        setContentView(R.layout.activity_configuracion);
        operaciones = new ViewModelProvider(this).get(OperacionesCuenta.class);
        vista = new VistaCuenta(this);
        mostrarCuenta(u);
        findViewById(R.id.cambiarClaveConfig).setOnClickListener(v -> cambiarClave());
        findViewById(R.id.privacidadConfig).setOnClickListener(v ->
                startActivity(new Intent(this, PrivacidadActivity.class)));
        findViewById(R.id.reenviarVerificacion).setOnClickListener(v -> vista.reenviar(operaciones, usuario()));
        findViewById(R.id.comprobarVerificacion).setOnClickListener(v -> operaciones.comprobar(usuario()));
        operaciones.estado().observe(this, this::mostrarOperacion);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (!operaciones.ocupado()) finish();
            }
        });
        findViewById(R.id.volverConfig).setOnClickListener(v->finish());
        configurarDescanso();
        findViewById(R.id.instagramConfig).setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.instagram.com/benimax.app/")));}catch(ActivityNotFoundException e){mensaje("No hay navegador disponible");}});
        findViewById(R.id.importarConfig).setOnClickListener(v->archivo.launch(new String[]{"application/json","text/plain","application/octet-stream"}));
        findViewById(R.id.salirConfig).setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Cerrar sesión").setMessage("Tus rutinas y sesiones guardadas se conservan.").setNegativeButton("Cancelar",null).setPositiveButton("Cerrar sesión",(d,i)->{
            if (operaciones.ocupado()) return;
            AvisosDescanso.cancelar(this, uid);
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(this,LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));finish();
        }).show());
    }

    private void configurarDescanso() {
        CompoundButton sonido = findViewById(R.id.sonidoDescansoConfig);
        CompoundButton vibracion = findViewById(R.id.vibracionDescansoConfig);
        sonido.setChecked(AvisosDescanso.sonido(this, uid));
        vibracion.setChecked(AvisosDescanso.vibracion(this, uid));
        CompoundButton.OnCheckedChangeListener guardar = (boton, marcado) ->
                AvisosDescanso.guardarPreferencia(this, uid, sonido.isChecked(), vibracion.isChecked());
        sonido.setOnCheckedChangeListener(guardar);
        vibracion.setOnCheckedChangeListener(guardar);
        findViewById(R.id.notificacionesConfig).setOnClickListener(v -> {
            SharedPreferences ajustes = getSharedPreferences("ajustes_dispositivo", MODE_PRIVATE);
            if (Build.VERSION.SDK_INT >= 33 && !AvisosDescanso.permitido(this)
                    && (!ajustes.getBoolean("permisoAvisosSolicitado", false)
                        || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
                ajustes.edit().putBoolean("permisoAvisosSolicitado", true).apply();
                permisoAvisos.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else if (Build.VERSION.SDK_INT >= 26) {
                startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
            } else {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
            }
        });
        findViewById(R.id.alarmaDescansoConfig).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT < 31) return;
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.fromParts("package", getPackageName(), null)));
            } catch (ActivityNotFoundException error) {
                mensaje(getString(R.string.descanso_alarma_no_disponible));
            }
        });
        if (getIntent().getBooleanExtra(AVISOS_DESCANSO, false)) {
            View titulo = findViewById(R.id.tituloDescansoConfig);
            titulo.post(() -> titulo.requestRectangleOnScreen(new Rect(0, 0, titulo.getWidth(),
                    titulo.getHeight() + sonido.getHeight() + vibracion.getHeight()), true));
        }
    }

    @Override protected void onResume() {
        super.onResume();
        mostrarPermisosDescanso();
    }

    private void mostrarPermisosDescanso() {
        if (uid == null || usuario() == null) return;
        boolean permitido = AvisosDescanso.permitido(this);
        ((TextView) findViewById(R.id.estadoAvisosDescansoConfig)).setText(!permitido
                ? R.string.descanso_permiso_denegado : AvisosDescanso.exacto(this)
                ? R.string.descanso_permiso_activo : R.string.descanso_permiso_aproximado);
        findViewById(R.id.alarmaDescansoConfig).setVisibility(
                permitido && !AvisosDescanso.exacto(this) ? View.VISIBLE : View.GONE);
        Entrenamiento sesion = new BorradorEntreno(this, uid).leer();
        if (sesion != null) AvisosDescanso.actualizar(this, sesion);
    }

    @Override protected void onStart() {
        super.onStart();
        FirebaseUser usuario = usuario();
        if (usuario == null) { finish(); return; }
        mostrarCuenta(usuario);
    }

    private FirebaseUser usuario() {
        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        return usuario != null && usuario.getUid().equals(uid) ? usuario : null;
    }

    private void mostrarCuenta(FirebaseUser usuario) {
        ((TextView) findViewById(R.id.cuentaActual)).setText(usuario.getEmail());
        boolean conClave = OperacionesCuenta.conClave(usuario);
        boolean ocupado = operaciones.ocupado();
        vista.verificacion(usuario, conClave, ocupado);
        View cambiar = findViewById(R.id.cambiarClaveConfig);
        cambiar.setVisibility(conClave ? View.VISIBLE : View.GONE);
        cambiar.setEnabled(!ocupado);
        findViewById(R.id.salirConfig).setEnabled(!ocupado);
        findViewById(R.id.volverConfig).setEnabled(!ocupado);
        findViewById(R.id.privacidadConfig).setEnabled(!ocupado);
    }

    private void mostrarOperacion(OperacionesCuenta.Estado estado) {
        FirebaseUser usuario = usuario();
        if (usuario == null) { finish(); return; }
        mostrarCuenta(usuario);
        if (estado == null) { vista.mensaje(0); return; }
        if (estado.cargando) { vista.carga(estado.accion); return; }
        if (estado.accion == OperacionesCuenta.Accion.CAMBIAR) {
            vista.mensaje(estado.error == null ? R.string.cuenta_clave_cambiada
                    : ErroresCuenta.mensaje(estado.error, estado.accion));
            return;
        }
        vista.resultadoVerificacion(estado, usuario);
    }

    private void cambiarClave() {
        FirebaseUser usuario = usuario();
        if (operaciones.ocupado() || !OperacionesCuenta.conClave(usuario)) return;
        View formulario = getLayoutInflater().inflate(R.layout.dialogo_cambiar_clave, null);
        EditText actual = formulario.findViewById(R.id.claveActual);
        EditText nueva = formulario.findViewById(R.id.claveNueva);
        EditText confirmacion = formulario.findViewById(R.id.claveRepetida);
        ((TextView) formulario.findViewById(R.id.requisitosCambioClave)).setText(vista.requisitosClave());
        AlertDialog dialogo = new MaterialAlertDialogBuilder(this).setTitle(R.string.cuenta_cambiar_clave)
                .setView(formulario).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.cuenta_cambiar_clave, null).show();
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (operaciones.ocupado() || usuario() == null) return;
            String anterior = actual.getText().toString();
            String siguiente = nueva.getText().toString();
            if (!vista.requerido(actual, anterior.isEmpty() ? R.string.cuenta_clave_requerida : 0)
                    || !vista.requerido(nueva, ValidacionCuenta.errorCambio(anterior, siguiente))
                    || !vista.requerido(confirmacion, ValidacionCuenta.errorConfirmacion(siguiente, confirmacion.getText().toString()))) {
                return;
            }
            dialogo.dismiss();
            operaciones.cambiar(usuario, anterior, siguiente);
        });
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
