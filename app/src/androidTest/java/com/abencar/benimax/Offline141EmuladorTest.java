package com.abencar.benimax;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.google.firebase.functions.FirebaseFunctions;

import org.junit.Before;
import org.junit.Test;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Ejecutar los dos métodos en procesos separados, con un cierre forzado entre ambos. */
public class Offline141EmuladorTest {
    private static final String CLAVE_PRUEBA = "Frase demo sin conexion 141";
    private Context app;
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private SharedPreferences prueba;

    @Before public void aislar() {
        assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("offline141")));
        app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertTrue(app.getPackageName().endsWith(".offline141test"));
        assertEquals("demo-benimax", FirebaseApp.getInstance().getOptions().getProjectId());
        auth = FirebaseAuth.getInstance();
        auth.useEmulator("127.0.0.1", 19699);
        db = FirebaseFirestore.getInstance();
        db.useEmulator("127.0.0.1", 18668);
        FirebaseFunctions.getInstance("europe-west1").useEmulator("127.0.0.1", 19501);
        prueba = app.getSharedPreferences("offline141_demo", Context.MODE_PRIVATE);
    }

    @Test public void prepararReinicio() throws Exception {
        conexionFirestore(true);
        String email = correo();
        auth.signOut();
        String uid = esperar(auth.createUserWithEmailAndPassword(email, CLAVE_PRUEBA)).getUser().getUid();
        Rutina plan = new Rutina(uid, "rutina-offline", false);
        plan.nombre = "Torso de prueba";
        plan.pasos.add(new Rutina.Paso("Press de prueba", 3, "10"));
        esperar(db.collection("usuarios").document(uid).collection("rutinas").document(plan.id).set(plan.datosPlan()));
        Rutina descargada = esperar(new RutinasUsuario(uid).paraEntrenar(plan.id));
        try (ActivityScenario<EntrenamientoActivity> a = abrir(descargada, null)) {
            conexionFirestore(false);
            registrarCarga(a);
            Entrenamiento borrador = new BorradorEntreno(app, uid).leer();
            assertNotNull(borrador);
            assertEquals(1, borrador.registradas());
            assertTrue(borrador.descanso.restante(SystemClock.elapsedRealtime()) > 0);
            assertTrue(prueba.edit().putString("email", email).putString("uid", uid)
                    .putString("borrador", borrador.id).commit());
        }
    }

    @Test public void recuperarYSincronizar() throws Exception {
        String uid = prueba.getString("uid", null);
        assertNotNull(uid);
        assertEquals(uid, auth.getUid());
        conexionFirestore(false);
        Rutina descargada = esperar(new RutinasUsuario(uid).paraEntrenar("rutina-offline"));
        assertNotNull(descargada);
        BorradorEntreno archivo = new BorradorEntreno(app, uid);
        ColaSesiones cola = new ColaSesiones(app, uid);
        Entrenamiento recuperado = archivo.leer();
        assertEquals(prueba.getString("borrador", ""), recuperado.id);
        assertEquals(42.5, recuperado.actual().series.get(0).peso, 0);
        assertEquals(10, recuperado.actual().series.get(0).reps);
        assertEquals(2, recuperado.actual().series.get(0).rir);
        assertTrue(recuperado.descanso.restante(SystemClock.elapsedRealtime()) > 0);

        try (ActivityScenario<EntrenamientoActivity> a = abrir(descargada, recuperado.id)) {
            finalizar(a);
        }
        assertNull(archivo.leer());
        assertEquals(1, cola.listar().size());
        SesionPendiente original = cola.listar().get(0);
        assertEquals(recuperado.id, original.id);

        // Una sesión en cola no impide empezar otra con la misma rutina.
        try (ActivityScenario<EntrenamientoActivity> a = abrir(descargada, null)) {
            registrarCarga(a);
            finalizar(a);
        }
        assertEquals(2, cola.listar().size());

        auth.signOut();
        String otra = esperar(auth.createUserWithEmailAndPassword(correo(), CLAVE_PRUEBA)).getUser().getUid();
        assertTrue(new ColaSesiones(app, otra).listar().isEmpty());
        assertNull(new BorradorEntreno(app, otra).leer());
        assertFalse(esperar(SincronizarSesiones.ejecutar(app, uid)));
        assertEquals(2, cola.listar().size());

        auth.signOut();
        esperar(auth.signInWithEmailAndPassword(prueba.getString("email", ""), CLAVE_PRUEBA));
        conexionFirestore(true);
        try (ActivityScenario<HistorialActivity> historial = ActivityScenario.launch(HistorialActivity.class)) {
            long limite = SystemClock.elapsedRealtime() + 40_000;
            while (!cola.listar().isEmpty() && SystemClock.elapsedRealtime() < limite) SystemClock.sleep(150);
            assertTrue("La sincronización automática debe confirmar las sesiones", cola.listar().isEmpty());
        }
        CollectionReference sesiones = db.collection("usuarios").document(uid).collection("sesiones");
        assertEquals(2, esperar(sesiones.limit(21).get(Source.SERVER)).size());
        assertEquals(original.datos, esperar(sesiones.document(original.id).get(Source.SERVER)).getData());

        assertTrue(cola.guardar(original));
        sincronizar(uid, cola);
        assertEquals(2, esperar(sesiones.limit(21).get(Source.SERVER)).size());

        recuperado.fechaFin = original.detalle().fin;
        assertTrue(cola.guardar(new SesionPendiente(recuperado, "Versión local distinta")));
        esperar(SincronizarSesiones.ejecutar(app, uid));
        assertEquals(SesionPendiente.Estado.CONFLICTO, cola.listar().get(0).estado);
        assertEquals(original.datos, esperar(sesiones.document(original.id).get(Source.SERVER)).getData());

        conexionFirestore(false);
        try (ActivityScenario<EntrenamientoActivity> a = abrir(descargada, null)) {
            registrarCarga(a);
            finalizar(a);
        }
        List<SesionPendiente> locales = cola.listar();
        assertEquals(2, locales.size());
        assertTrue(esperar(BorradoCuenta.solicitar(uid)));
        esperar(BorradoCuenta.cerrarSesion(app, uid));
        assertNull(auth.getUid());
        assertTrue(cola.listar().isEmpty());
        assertFalse(esperar(SincronizarSesiones.ejecutar(app, uid)));
    }

    private ActivityScenario<EntrenamientoActivity> abrir(Rutina rutina, String id) {
        Intent intent = new Intent(app, EntrenamientoActivity.class).putExtra(Rutina.EXTRA, rutina);
        if (id != null) intent.putExtra("retomar", id);
        return ActivityScenario.launch(intent);
    }

    private void registrarCarga(ActivityScenario<EntrenamientoActivity> a) {
        a.onActivity(p -> {
            LinearLayout tarjetas = p.findViewById(R.id.tarjetasEjerciciosEntreno);
            tarjetas.getChildAt(0).findViewById(R.id.opcionesTarjetaEntreno).performClick();
            ((EditText) p.findViewById(R.id.etPeso)).setText("42.5");
            ((EditText) p.findViewById(R.id.etReps)).setText("10");
            ((EditText) p.findViewById(R.id.etRir)).setText("2");
            p.findViewById(R.id.btnGuardarSerie).performClick();
            p.findViewById(R.id.volverListaEntreno).performClick();
        });
    }

    private void finalizar(ActivityScenario<EntrenamientoActivity> a) {
        a.onActivity(p -> {
            p.findViewById(R.id.finalizarDesdeLista).performClick();
            assertTrue(p.findViewById(R.id.btnCerrarEntreno).isEnabled());
            p.findViewById(R.id.btnCerrarEntreno).performClick();
        });
    }

    private void sincronizar(String uid, ColaSesiones cola) throws Exception {
        for (int i = 0; i < 10 && !cola.listar().isEmpty(); i++) {
            esperar(SincronizarSesiones.ejecutar(app, uid));
            SystemClock.sleep(150);
        }
        assertTrue(cola.listar().isEmpty());
    }

    private <T> T esperar(Task<T> tarea) throws Exception {
        return Tasks.await(tarea, 25, TimeUnit.SECONDS);
    }

    private void conexionFirestore(boolean disponible) throws Exception {
        // disableNetwork detiene los listeners, pero el SDK usa RPC directas para las transacciones.
        HttpURLConnection control = (HttpURLConnection) new URL("http://127.0.0.1:18669/"
                + (disponible ? "conectar" : "cortar")).openConnection();
        try {
            control.setConnectTimeout(5000);
            control.setReadTimeout(5000);
            assertEquals(204, control.getResponseCode());
        } finally {
            control.disconnect();
        }
        esperar(disponible ? db.enableNetwork() : db.disableNetwork());
    }

    private String correo() { return "offline141-" + UUID.randomUUID() + "@example.test"; }
}
