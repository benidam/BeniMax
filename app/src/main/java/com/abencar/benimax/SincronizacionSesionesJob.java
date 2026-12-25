package com.abencar.benimax;

import android.app.job.JobParameters;
import android.app.job.JobService;

import com.google.firebase.auth.FirebaseAuth;

public class SincronizacionSesionesJob extends JobService {
    private JobParameters activo;

    @Override public boolean onStartJob(JobParameters parametros) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return false;
        activo = parametros;
        SincronizarSesiones.ejecutar(this, uid).addOnCompleteListener(tarea -> {
            if (activo != parametros) return;
            activo = null;
            String actual = FirebaseAuth.getInstance().getUid();
            boolean reintentar = actual != null && (!tarea.isSuccessful()
                    || Boolean.TRUE.equals(tarea.getResult())
                    || SincronizarSesiones.hayPendientes(new ColaSesiones(this, actual)));
            jobFinished(parametros, reintentar);
        });
        return true;
    }

    @Override public boolean onStopJob(JobParameters parametros) {
        activo = null;
        return FirebaseAuth.getInstance().getUid() != null;
    }
}
