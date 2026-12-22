package com.abencar.benimax;

import android.content.SharedPreferences;
import android.widget.EditText;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

// Una nota por nombre de ejercicio y UID, en el archivo privado del perfil.
final class NotasEjercicio {
    static void editar(AppCompatActivity pantalla, String uid, String nombre) {
        if (!uid.equals(FirebaseAuth.getInstance().getUid())) return;
        SharedPreferences datos = pantalla.getSharedPreferences("perfil", 0);
        String clave = uid + "/nota/" + nombre;
        EditText texto = new EditText(pantalla);
        texto.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        texto.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1500)});
        texto.setText(datos.getString(clave, ""));
        new MaterialAlertDialogBuilder(pantalla).setTitle("Notas · " + nombre)
                .setView(texto).setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", (d,i) -> {
                    if (uid.equals(FirebaseAuth.getInstance().getUid())) datos.edit().putString(clave,texto.getText().toString().trim()).apply();
                }).setNeutralButton("Eliminar", (d,i) -> new MaterialAlertDialogBuilder(pantalla)
                        .setMessage("¿Eliminar tu nota de este ejercicio?").setNegativeButton("Cancelar",null)
                        .setPositiveButton("Eliminar",(a,b)-> { if(uid.equals(FirebaseAuth.getInstance().getUid())) datos.edit().remove(clave).apply(); }).show()).show();
    }
}
