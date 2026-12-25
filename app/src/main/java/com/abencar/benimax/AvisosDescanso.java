package com.abencar.benimax;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;

public final class AvisosDescanso extends BroadcastReceiver {
    static final String RETOMAR = "retomar";
    static final String CUENTA = "cuentaAvisoDescanso";
    static final int NOTIFICACION = 142;
    private static final String EN_CURSO = "descanso_en_curso";
    private static final long MAXIMO_RETRASO = 120_000L;
    private static boolean vigilando;

    static void vigilarCuenta(Context contexto) {
        if (vigilando) return;
        vigilando = true;
        Context app = contexto.getApplicationContext();
        FirebaseAuth.getInstance().addAuthStateListener(auth -> {
            String uid = estado(app).getString("uid", null);
            if (uid != null && !uid.equals(auth.getUid())) cancelar(app, uid);
        });
    }

    static boolean permitido(Context contexto) {
        return (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(contexto,
                Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
                && contexto.getSystemService(NotificationManager.class).areNotificationsEnabled();
    }

    static boolean exacto(Context contexto) {
        return Build.VERSION.SDK_INT < 31 || contexto.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    static void actualizar(Context contexto, Entrenamiento sesion) {
        if (!sesion.uid.equals(FirebaseAuth.getInstance().getUid())) return;
        vigilarCuenta(contexto);
        long fin = sesion.descanso.vencimiento();
        if (sesion.fechaFin != 0 || fin == 0 || !permitido(contexto)) {
            cancelar(contexto, sesion.uid);
            return;
        }
        long restante = fin - SystemClock.elapsedRealtime();
        if (restante <= 0) {
            terminar(contexto, sesion);
            return;
        }

        SharedPreferences estado = estado(contexto);
        if (!coincide(estado, sesion) && !estado.edit().clear().putString("uid", sesion.uid)
                .putString("sesion", sesion.id).putLong("fin", fin).commit()) return;

        AlarmManager alarmas = contexto.getSystemService(AlarmManager.class);
        PendingIntent aviso = alarma(contexto);
        boolean programada = false;
        if (exacto(contexto)) {
            try {
                alarmas.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, fin, aviso);
                programada = true;
            } catch (SecurityException revocado) {
                // El acceso especial se puede revocar mientras está abierta la aplicación.
            }
        }
        if (!programada) alarmas.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, fin, aviso);
        notificar(contexto, sesion, restante);
    }

    @Override public void onReceive(Context contexto, Intent intent) {
        String uid = estado(contexto).getString("uid", null);
        if (uid == null) return;
        if (!uid.equals(FirebaseAuth.getInstance().getUid())) {
            cancelar(contexto, uid);
            return;
        }
        Entrenamiento sesion = new BorradorEntreno(contexto, uid).leer();
        if (sesion == null || sesion.fechaFin != 0 || sesion.descanso.vencimiento() == 0) {
            cancelar(contexto, uid);
        } else {
            terminar(contexto, sesion);
        }
    }

    private static void terminar(Context contexto, Entrenamiento sesion) {
        SharedPreferences estado = estado(contexto);
        if (!coincide(estado, sesion) || estado.getBoolean("avisado", false)) return;
        long retraso = SystemClock.elapsedRealtime() - sesion.descanso.vencimiento();
        if (retraso < 0) return;
        if (retraso > MAXIMO_RETRASO || !permitido(contexto)) {
            cancelar(contexto, sesion.uid);
            return;
        }
        if (!estado.edit().putBoolean("avisado", true).commit()) return;
        contexto.getSystemService(AlarmManager.class).cancel(alarma(contexto));
        notificar(contexto, sesion, 0);
    }

    static void cancelar(Context contexto, String uid) {
        SharedPreferences estado = estado(contexto);
        if (!uid.equals(estado.getString("uid", null))) return;
        if (!estado.edit().clear().commit()) {
            Log.w("BeniMax", "No se pudo borrar el estado del aviso de descanso");
        }
        contexto.getSystemService(AlarmManager.class).cancel(alarma(contexto));
        contexto.getSystemService(NotificationManager.class).cancel(NOTIFICACION);
    }

    private static boolean coincide(SharedPreferences estado, Entrenamiento sesion) {
        return sesion.uid.equals(estado.getString("uid", null))
                && sesion.id.equals(estado.getString("sesion", null))
                && sesion.descanso.vencimiento() == estado.getLong("fin", 0);
    }

    private static PendingIntent alarma(Context contexto) {
        return PendingIntent.getBroadcast(contexto, NOTIFICACION, new Intent(contexto, AvisosDescanso.class),
                PendingIntent.FLAG_IMMUTABLE);
    }

    private static SharedPreferences estado(Context contexto) {
        return contexto.getSharedPreferences("aviso_descanso", Context.MODE_PRIVATE);
    }

    static boolean sonido(Context contexto, String uid) {
        return perfil(contexto).getBoolean(uid + "/sonidoDescanso", true);
    }

    static boolean vibracion(Context contexto, String uid) {
        return perfil(contexto).getBoolean(uid + "/vibracionDescanso", false);
    }

    static void guardarPreferencia(Context contexto, String uid, boolean sonido, boolean vibracion) {
        if (!uid.equals(FirebaseAuth.getInstance().getUid())) return;
        perfil(contexto).edit().putBoolean(uid + "/sonidoDescanso", sonido)
                .putBoolean(uid + "/vibracionDescanso", vibracion).apply();
    }

    private static SharedPreferences perfil(Context contexto) {
        return contexto.getSharedPreferences("perfil", Context.MODE_PRIVATE);
    }

    private static void notificar(Context contexto, Entrenamiento sesion, long restante) {
        boolean activo = restante > 0;
        boolean sonido = !activo && sonido(contexto, sesion.uid);
        boolean vibracion = !activo && vibracion(contexto, sesion.uid);
        String canal = activo ? EN_CURSO : "descanso_fin_" + (sonido ? 1 : 0) + (vibracion ? 1 : 0);
        NotificationManager notificaciones = contexto.getSystemService(NotificationManager.class);
        int titulo = activo ? R.string.descanso_aviso_activo : R.string.descanso_listo;
        if (Build.VERSION.SDK_INT >= 26 && notificaciones.getNotificationChannel(canal) == null) {
            int nombre = activo ? R.string.descanso_aviso_activo : sonido
                    ? (vibracion ? R.string.descanso_canal_ambos : R.string.descanso_canal_sonido)
                    : (vibracion ? R.string.descanso_canal_vibracion : R.string.descanso_canal_silencio);
            NotificationChannel configuracion = new NotificationChannel(canal, contexto.getString(nombre),
                    sonido || vibracion ? NotificationManager.IMPORTANCE_DEFAULT : NotificationManager.IMPORTANCE_LOW);
            configuracion.setSound(sonido ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) : null,
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build());
            configuracion.enableVibration(vibracion);
            if (vibracion) configuracion.setVibrationPattern(new long[]{0, 250, 120, 250});
            notificaciones.createNotificationChannel(configuracion);
        }
        Intent destino = new Intent(contexto, EntrenamientoActivity.class)
                .putExtra(RETOMAR, sesion.id).putExtra(CUENTA, sesion.uid)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent abrir = PendingIntent.getActivity(contexto, NOTIFICACION, destino,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_CANCEL_CURRENT);
        NotificationCompat.Builder notificacion = new NotificationCompat.Builder(contexto, canal)
                .setSmallIcon(R.drawable.ic_clock).setContentTitle(contexto.getString(titulo))
                .setContentText(contexto.getString(R.string.descanso_volver_entreno)).setContentIntent(abrir)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPriority(sonido || vibracion ? NotificationCompat.PRIORITY_DEFAULT : NotificationCompat.PRIORITY_LOW)
                .setOngoing(activo).setAutoCancel(!activo).setSilent(!sonido && !vibracion);
        if (activo) notificacion.setWhen(System.currentTimeMillis() + restante).setUsesChronometer(true)
                .setChronometerCountDown(true).setTimeoutAfter(restante + 1500);
        if (Build.VERSION.SDK_INT < 26) {
            if (sonido) notificacion.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
            if (vibracion) notificacion.setVibrate(new long[]{0, 250, 120, 250});
        }
        // Cambiar de canal actualizando el mismo ID puede conservar el canal anterior.
        if (!activo) notificaciones.cancel(NOTIFICACION);
        try {
            notificaciones.notify(NOTIFICACION, notificacion.build());
        } catch (SecurityException revocado) {
            // La preferencia puede cambiar con la pantalla de ajustes abierta.
        }
    }
}
