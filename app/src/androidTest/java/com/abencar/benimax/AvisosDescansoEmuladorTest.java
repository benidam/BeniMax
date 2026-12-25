package com.abencar.benimax;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.widget.CompoundButton;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import org.junit.Before;
import org.junit.Test;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class AvisosDescansoEmuladorTest {
    private Context app;
    private FirebaseAuth auth;
    private String uid;
    private BorradorEntreno borrador;

    @Before public void entornoAislado() {
        assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("descanso142")));
        app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertTrue(app.getPackageName().endsWith(".offline141test"));
        assertEquals("demo-benimax", FirebaseApp.getInstance().getOptions().getProjectId());
        auth = FirebaseAuth.getInstance();
        auth.useEmulator("127.0.0.1", 19699);
        FirebaseFirestore.getInstance().useEmulator("127.0.0.1", 18668);
    }

    @Test public void sinPermisoSegundosRotacionYCancelacion() throws Exception {
        cuenta();
        assertFalse(AvisosDescanso.permitido(app));
        try (ActivityScenario<EntrenamientoActivity> a = abrir(90)) {
            iniciar(a);
            long inicial = borrador.leer().descanso.vencimiento();
            a.recreate();
            assertEquals(inicial, borrador.leer().descanso.vencimiento());
            a.onActivity(p -> p.findViewById(R.id.btnPausa).performClick());
            assertFalse(borrador.leer().descanso.activo());
            long pausa = borrador.leer().descanso.restante(SystemClock.elapsedRealtime());
            a.onActivity(p -> p.findViewById(R.id.btnMasTiempo).performClick());
            assertEquals(pausa + 30_000, borrador.leer().descanso.restante(SystemClock.elapsedRealtime()));
            a.onActivity(p -> p.findViewById(R.id.btnMenosTiempo).performClick());
            assertEquals(pausa, borrador.leer().descanso.restante(SystemClock.elapsedRealtime()));
            a.onActivity(p -> p.findViewById(R.id.btnSaltar).performClick());
            assertEquals(0, borrador.leer().descanso.vencimiento());
            assertNull(notificacion());
        }
    }

    @Test public void pantallaBloqueadaPreferenciasYCambioDeCuenta() throws Exception {
        cuenta();
        assertTrue(AvisosDescanso.permitido(app));
        assertTrue(AvisosDescanso.exacto(app));
        try (ActivityScenario<ConfiguracionActivity> a = ActivityScenario.launch(ConfiguracionActivity.class)) {
            a.onActivity(p -> {
                CompoundButton sonido = p.findViewById(R.id.sonidoDescansoConfig);
                CompoundButton vibracion = p.findViewById(R.id.vibracionDescansoConfig);
                assertTrue(sonido.isChecked());
                assertFalse(vibracion.isChecked());
                sonido.performClick();
                assertFalse(AvisosDescanso.sonido(app, uid));
                assertFalse(AvisosDescanso.vibracion(app, uid));
                vibracion.performClick();
                assertTrue(AvisosDescanso.vibracion(app, uid));
                sonido.performClick();
                assertTrue(AvisosDescanso.sonido(app, uid));
            });
        }
        try (ActivityScenario<EntrenamientoActivity> a = abrir(8)) {
            iniciar(a);
            esperarHasta(() -> "descanso_en_curso".equals(canal()), 4000);
            assertNotNull(notificacion().getNotification().contentIntent);
            try {
                shell("input keyevent KEYCODE_HOME");
                shell("input keyevent KEYCODE_SLEEP");
                esperarHasta(() -> !app.getSystemService(android.os.PowerManager.class).isInteractive(), 4000);
                esperarHasta(() -> "descanso_fin_11".equals(canal()), 20_000);
                NotificationManager avisos = app.getSystemService(NotificationManager.class);
                assertNotNull(avisos.getNotificationChannel("descanso_fin_11").getSound());
                assertTrue(avisos.getNotificationChannel("descanso_fin_11").shouldVibrate());
                long primera = notificacion().getPostTime();
                InstrumentationRegistry.getInstrumentation().runOnMainSync(
                        () -> new AvisosDescanso().onReceive(app, new Intent()));
                assertEquals(primera, notificacion().getPostTime());
            } finally {
                shell("input keyevent KEYCODE_WAKEUP");
                shell("wm dismiss-keyguard");
            }
        }
        try (ActivityScenario<EntrenamientoActivity> a = abrir(8)) {
            iniciar(a);
            esperarHasta(() -> "descanso_en_curso".equals(canal()), 4000);
            String otra = nuevaCuenta();
            esperarHasta(() -> notificacion() == null, 4000);
            assertTrue(AvisosDescanso.sonido(app, otra));
            assertFalse(AvisosDescanso.vibracion(app, otra));
            assertNull(new BorradorEntreno(app, otra).leer());
            assertNotNull(borrador.leer());
        }
    }

    @Test public void primerPlanoSinAlarmasExactasYAvisoSilencioso() throws Exception {
        cuenta();
        assertTrue(AvisosDescanso.permitido(app));
        assertFalse(AvisosDescanso.exacto(app));
        AvisosDescanso.guardarPreferencia(app, uid, false, false);
        try (ActivityScenario<EntrenamientoActivity> a = abrir(5)) {
            iniciar(a);
            esperarHasta(() -> "descanso_en_curso".equals(canal()), 4000);
            esperarHasta(() -> "descanso_fin_00".equals(canal()), 10_000);
            NotificationManager avisos = app.getSystemService(NotificationManager.class);
            assertNull(avisos.getNotificationChannel("descanso_fin_00").getSound());
            assertFalse(avisos.getNotificationChannel("descanso_fin_00").shouldVibrate());
            a.onActivity(p -> {
                TextView estado = p.findViewById(R.id.estadoDescanso);
                assertEquals(p.getString(R.string.descanso_listo), estado.getText().toString());
                try {
                    notificacion().getNotification().contentIntent.send();
                } catch (android.app.PendingIntent.CanceledException error) {
                    throw new AssertionError(error);
                }
                p.findViewById(R.id.btnPausa).performClick();
            });
            esperarHasta(() -> "descanso_en_curso".equals(canal()), 4000);
            a.onActivity(p -> p.findViewById(R.id.btnSaltar).performClick());
            esperarHasta(() -> notificacion() == null, 4000);
        }
    }

    @Test public void prepararCierreDeProceso() throws Exception {
        cuenta();
        try (ActivityScenario<EntrenamientoActivity> a = abrir(120)) {
            iniciar(a);
            Entrenamiento s = borrador.leer();
            assertTrue(app.getSharedPreferences("prueba_descanso", Context.MODE_PRIVATE).edit()
                    .putString("uid", uid).putString("sesion", s.id)
                    .putLong("fin", s.descanso.vencimiento()).commit());
        }
    }

    @Test public void recuperarTrasCerrarProceso() throws Exception {
        android.content.SharedPreferences datos = app.getSharedPreferences("prueba_descanso", Context.MODE_PRIVATE);
        assertEquals(datos.getString("uid", null), auth.getUid());
        esperar(FirebaseFirestore.getInstance().disableNetwork());
        Entrenamiento s = new BorradorEntreno(app, auth.getUid()).leer();
        assertNotNull(s);
        assertEquals(datos.getString("sesion", ""), s.id);
        assertEquals(datos.getLong("fin", 0), s.descanso.vencimiento());
        assertTrue(s.descanso.restante(SystemClock.elapsedRealtime()) > 0);
        Intent destino = new Intent(app, EntrenamientoActivity.class)
                .putExtra(AvisosDescanso.CUENTA, s.uid).putExtra(AvisosDescanso.RETOMAR, s.id);
        try (ActivityScenario<EntrenamientoActivity> a = ActivityScenario.launch(destino)) {
            a.onActivity(p -> {
                TextView tiempo = p.findViewById(R.id.tvTemporizador);
                assertNotEquals("00:00", tiempo.getText().toString());
            });
            esperarHasta(() -> "descanso_en_curso".equals(canal()), 4000);
        }
    }

    private void cuenta() throws Exception {
        uid = nuevaCuenta();
        borrador = new BorradorEntreno(app, uid);
        esperar(FirebaseFirestore.getInstance().disableNetwork());
    }

    private String nuevaCuenta() throws Exception {
        auth.signOut();
        return esperar(auth.createUserWithEmailAndPassword(
                "descanso-" + UUID.randomUUID() + "@example.test", "Contraseña de prueba 142")).getUser().getUid();
    }

    private ActivityScenario<EntrenamientoActivity> abrir(int segundos) {
        Rutina plan = new Rutina(uid, "descanso-142", false);
        plan.nombre = "Rutina de pruebas";
        plan.pasos.add(new Rutina.Paso("Press de prueba", 3, "10", segundos));
        return ActivityScenario.launch(new Intent(app, EntrenamientoActivity.class).putExtra(Rutina.EXTRA, plan));
    }

    private void iniciar(ActivityScenario<EntrenamientoActivity> a) {
        a.onActivity(p -> {
            p.findViewById(R.id.tarjetasEjerciciosEntreno).findViewById(R.id.opcionesTarjetaEntreno).performClick();
            p.findViewById(R.id.btnPausa).performClick();
        });
    }

    private String canal() {
        StatusBarNotification activa = notificacion();
        return activa == null ? "" : activa.getNotification().getChannelId();
    }

    private StatusBarNotification notificacion() {
        StatusBarNotification resultado = null;
        for (StatusBarNotification aviso : app.getSystemService(NotificationManager.class).getActiveNotifications()) {
            assertEquals(AvisosDescanso.NOTIFICACION, aviso.getId());
            assertNull("Solo debe existir un aviso de descanso", resultado);
            resultado = aviso;
        }
        return resultado;
    }

    private void esperarHasta(BooleanSupplier condicion, long maximo) {
        long limite = SystemClock.elapsedRealtime() + maximo;
        while (!condicion.getAsBoolean() && SystemClock.elapsedRealtime() < limite) SystemClock.sleep(100);
        assertTrue("No se alcanzó el estado esperado", condicion.getAsBoolean());
    }

    private void shell(String orden) throws Exception {
        ParcelFileDescriptor salida = InstrumentationRegistry.getInstrumentation().getUiAutomation()
                .executeShellCommand(orden);
        try (ParcelFileDescriptor.AutoCloseInputStream entrada = new ParcelFileDescriptor.AutoCloseInputStream(salida)) {
            byte[] bloque = new byte[256];
            while (entrada.read(bloque) != -1) { }
        }
    }

    private <T> T esperar(Task<T> tarea) throws Exception {
        return Tasks.await(tarea, 25, TimeUnit.SECONDS);
    }
}
