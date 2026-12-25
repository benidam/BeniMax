package com.abencar.benimax;

import java.io.Serializable;
import java.util.Map;

final class SesionPendiente implements Serializable {
    private static final long serialVersionUID = 1L;
    enum Estado { PENDIENTE, PERMISO, CONFLICTO, RECHAZADA }

    final String uid, id;
    final Map<String, Object> datos;
    final Estado estado;

    SesionPendiente(Entrenamiento sesion, String nombre) {
        this(sesion.uid, sesion.id, SesionGuardada.documento(sesion, nombre), Estado.PENDIENTE);
    }

    private SesionPendiente(String uid, String id, Map<String, Object> datos, Estado estado) {
        this.uid = uid;
        this.id = id;
        this.datos = datos;
        this.estado = estado;
    }

    boolean pertenece(String cuenta, String clave) {
        return uid.equals(cuenta) && id.equals(clave) && uid.equals(datos.get("uid"));
    }

    SesionPendiente conEstado(Estado nuevo) {
        return new SesionPendiente(uid, id, datos, nuevo);
    }

    Estado comparar(Map<String, Object> remoto) {
        if (remoto == null) return Estado.PENDIENTE;
        return datos.equals(remoto) ? null : Estado.CONFLICTO;
    }

    SesionGuardada detalle() {
        return new SesionGuardada(id, uid, datos);
    }
}
