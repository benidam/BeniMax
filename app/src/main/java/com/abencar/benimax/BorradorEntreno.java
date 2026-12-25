package com.abencar.benimax;

import android.content.Context;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.AtomicFile;
import android.util.Base64;
import android.util.Log;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;

// Archivo privado por cuenta, excluido de las copias automáticas de Android.
final class BorradorEntreno {
    private final String uid;
    private final AtomicFile archivo;
    private final Context app;

    BorradorEntreno(Context contexto, String uid) {
        this.uid = uid;
        app = contexto.getApplicationContext();
        String clave = Base64.encodeToString(uid.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP | Base64.URL_SAFE);
        archivo = new AtomicFile(new File(contexto.getNoBackupFilesDir(), "entreno_" + clave));
    }

    Entrenamiento leer() {
        try (ObjectInputStream entrada = new ObjectInputStream(archivo.openRead())) {
            Entrenamiento e = (Entrenamiento) entrada.readObject();
            if (!uid.equals(e.uid) || !uid.equals(e.plan.uid) || !e.rutinaId.equals(e.plan.id)) return null;
            e.ajustarReloj(SystemClock.elapsedRealtime(), System.currentTimeMillis(), arranque());
            return e;
        } catch (FileNotFoundException vacio) {
            return null;
        } catch (IOException | ClassNotFoundException | RuntimeException error) {
            Log.e("BeniMax", "Borrador ilegible", error);
            return null;
        }
    }

    boolean guardar(Entrenamiento e) {
        if (!uid.equals(e.uid) || e.plan == null) return false;
        FileOutputStream salida = null;
        try {
            e.guardarReloj(SystemClock.elapsedRealtime(), System.currentTimeMillis(), arranque());
            salida = archivo.startWrite();
            ObjectOutputStream datos = new ObjectOutputStream(salida);
            datos.writeObject(e);
            datos.flush();
            archivo.finishWrite(salida);
            return true;
        } catch (IOException error) {
            archivo.failWrite(salida);
            Log.e("BeniMax", "Error al guardar el entrenamiento", error);
            return false;
        }
    }

    boolean retirar(String id) {
        Entrenamiento anterior = leer();
        if (anterior == null || !id.equals(anterior.id)) return true;
        archivo.delete();
        return !archivo.getBaseFile().exists() && !new File(archivo.getBaseFile() + ".bak").exists();
    }

    void borrarDatosCuenta() {
        archivo.delete();
    }

    private int arranque() {
        return Settings.Global.getInt(app.getContentResolver(), Settings.Global.BOOT_COUNT, -1) + 1;
    }
}
