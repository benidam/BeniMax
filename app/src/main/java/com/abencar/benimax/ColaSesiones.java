package com.abencar.benimax;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Base64;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class ColaSesiones {
    private static final MutableLiveData<Cambio> cambios = new MutableLiveData<>();

    static final class Cambio {
        final String uid;
        final boolean confirmado;
        Cambio(String uid, boolean confirmado) { this.uid = uid; this.confirmado = confirmado; }
    }

    private final String uid;
    private final File carpeta;

    ColaSesiones(Context contexto, String uid) {
        this.uid = uid;
        String clave = Base64.encodeToString(uid.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP | Base64.URL_SAFE);
        carpeta = new File(contexto.getNoBackupFilesDir(), "sesiones_pendientes_" + clave);
    }

    static LiveData<Cambio> cambios() { return cambios; }

    List<SesionPendiente> listar() {
        synchronized (ColaSesiones.class) {
            List<SesionPendiente> lista = new ArrayList<>();
            String[] nombres = carpeta.list();
            if (nombres == null) return lista;
            Set<String> ids = new HashSet<>();
            for (String nombre : nombres) {
                if (nombre.endsWith(".bak")) nombre = nombre.substring(0, nombre.length() - 4);
                if (idValido(nombre)) ids.add(nombre);
            }
            for (String id : ids) {
                SesionPendiente entrada = leer(id);
                if (entrada != null) lista.add(entrada);
            }
            lista.sort(Comparator.comparingLong(e -> (Long) e.datos.get("finMs")));
            return lista;
        }
    }

    boolean guardar(SesionPendiente entrada) {
        synchronized (ColaSesiones.class) {
            if (!idValido(entrada.id) || !entrada.pertenece(uid, entrada.id)) return false;
            SesionPendiente anterior = leer(entrada.id);
            if (anterior != null) return anterior.datos.equals(entrada.datos);
            if (!escribir(entrada)) return false;
            cambios.postValue(new Cambio(uid, false));
            return true;
        }
    }

    boolean contiene(String id) {
        synchronized (ColaSesiones.class) { return leer(id) != null; }
    }

    boolean actualizar(SesionPendiente original, SesionPendiente.Estado estado) {
        synchronized (ColaSesiones.class) {
            SesionPendiente anterior = leer(original.id);
            if (anterior == null || !original.datos.equals(anterior.datos)) return false;
            if (estado == null) {
                archivo(original.id).delete();
                if (leer(original.id) != null) return false;
            } else if (!escribir(anterior.conEstado(estado))) return false;
            cambios.postValue(new Cambio(uid, estado == null));
            return true;
        }
    }

    boolean borrarCuenta() {
        synchronized (ColaSesiones.class) {
            File[] archivos = carpeta.listFiles();
            if (archivos == null) return !carpeta.exists();
            for (File fichero : archivos) fichero.delete();
            boolean borrada = carpeta.delete();
            cambios.postValue(new Cambio(uid, false));
            return borrada;
        }
    }

    private SesionPendiente leer(String id) {
        if (!idValido(id)) return null;
        try (ObjectInputStream entrada = new ObjectInputStream(archivo(id).openRead())) {
            SesionPendiente sesion = (SesionPendiente) entrada.readObject();
            if (!sesion.pertenece(uid, id)) return null;
            sesion.detalle();
            return sesion;
        } catch (FileNotFoundException vacio) {
            return null;
        } catch (IOException | ClassNotFoundException | RuntimeException error) {
            Log.e("BeniMax", "No se pudo leer una sesión local", error);
            return null;
        }
    }

    private boolean escribir(SesionPendiente sesion) {
        if (!carpeta.isDirectory() && !carpeta.mkdirs()) return false;
        AtomicFile destino = archivo(sesion.id);
        FileOutputStream salida = null;
        try {
            salida = destino.startWrite();
            ObjectOutputStream datos = new ObjectOutputStream(salida);
            datos.writeObject(sesion);
            datos.flush();
            destino.finishWrite(salida);
            SesionPendiente persistida = leer(sesion.id);
            return persistida != null && persistida.estado == sesion.estado && sesion.datos.equals(persistida.datos);
        } catch (IOException error) {
            destino.failWrite(salida);
            Log.e("BeniMax", "No se pudo guardar una sesión local", error);
            return false;
        }
    }

    private AtomicFile archivo(String id) { return new AtomicFile(new File(carpeta, id)); }

    private static boolean idValido(String id) {
        return id != null && id.matches("[a-zA-Z0-9_-]{1,128}");
    }
}
