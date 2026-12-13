package com.abencar.benimax;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.firebase.auth.FirebaseAuth;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MiProgresoActivity extends AppCompatActivity {
    private final SimpleDateFormat fecha = new SimpleDateFormat("dd/MM/yyyy · HH:mm:ss", Locale.ROOT);
    private HistorialPeso historial;
    private ListView lista;
    private View cabecera;
    private EditText peso;
    private Button guardar, reintentar, anteriores;
    private TextView aviso;
    private ArrayAdapter<RegistroPeso> filas;
    private final FirebaseAuth.AuthStateListener cambioSesion = auth -> comprobarSesion();

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        historial = new ViewModelProvider(this).get(HistorialPeso.class);
        if (!comprobarSesion()) return;
        setContentView(R.layout.activity_mi_progreso);
        findViewById(R.id.volverProgreso).setOnClickListener(v -> finish());
        configurarLista();
        peso = cabecera.findViewById(R.id.pesoCorporal);
        // El teclado es decimal, pero al pegar se valida el texto completo, incluido el signo.
        peso.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        guardar = cabecera.findViewById(R.id.registrarPeso);
        aviso = cabecera.findViewById(R.id.estadoPeso);
        reintentar = cabecera.findViewById(R.id.reintentarPeso);
        peso.setText(historial.borrador);
        guardar.setOnClickListener(v -> registrar());
        reintentar.setOnClickListener(v -> historial.cargar());
        anteriores.setOnClickListener(v -> historial.cargar());
        historial.estado.observe(this, this::mostrarEstado);
        if (historial.estado.getValue() == null) historial.cargar();
    }

    private void configurarLista() {
        lista = findViewById(R.id.listaPesos);
        lista.setItemsCanFocus(true);
        cabecera = getLayoutInflater().inflate(R.layout.cabecera_progreso, lista, false);
        anteriores = (Button) getLayoutInflater().inflate(R.layout.pie_progreso, lista, false);
        lista.addHeaderView(cabecera, null, false);
        lista.addFooterView(anteriores, null, false);
        filas = new ArrayAdapter<RegistroPeso>(this, R.layout.item_peso, historial.registros) {
            @Override
            public View getView(int posicion, View fila, ViewGroup padre) {
                if (fila == null) fila = getLayoutInflater().inflate(R.layout.item_peso, padre, false);
                RegistroPeso registro = getItem(posicion);
                TextView dia = fila.findViewById(R.id.fechaMedicion);
                TextView valor = fila.findViewById(R.id.valorMedicion);
                dia.setText(fecha.format(new Date(registro.fechaMillis)));
                valor.setText(getString(R.string.peso_en_kg, RegistroPeso.kilos(registro.gramos)));
                return fila;
            }
        };
        lista.setAdapter(filas);
    }

    private void registrar() {
        if (!comprobarSesion() || !historial.puedeGuardar()) return;
        int gramos;
        try {
            gramos = RegistroPeso.leerGramos(peso.getText().toString());
        } catch (IllegalArgumentException error) {
            peso.setError(getString(R.string.peso_invalido));
            peso.requestFocus();
            return;
        }
        peso.setError(null);
        peso.clearFocus();
        InputMethodManager teclado = getSystemService(InputMethodManager.class);
        if (teclado != null) teclado.hideSoftInputFromWindow(peso.getWindowToken(), 0);
        historial.guardar(gramos);
    }

    private void mostrarEstado(HistorialPeso.Estado estado) {
        if (!comprobarSesion()) return;
        if (estado == HistorialPeso.Estado.SESION) {
            cerrar();
            return;
        }
        if (historial.guardado) {
            historial.guardado = false;
            peso.setText("");
            lista.setSelection(0);
            Toast.makeText(this, R.string.peso_guardado, Toast.LENGTH_SHORT).show();
        }

        boolean disponible = historial.puedeGuardar();
        guardar.setEnabled(disponible);
        guardar.setAlpha(disponible ? 1f : 0.45f);
        peso.setEnabled(disponible);
        boolean repetir = estado == HistorialPeso.Estado.ERROR_LECTURA
                || estado == HistorialPeso.Estado.SIN_PERMISO || estado == HistorialPeso.Estado.PENDIENTE;
        reintentar.setVisibility(repetir ? View.VISIBLE : View.GONE);
        if (repetir) lista.setSelection(0);
        anteriores.setVisibility(historial.hayMas ? View.VISIBLE : View.GONE);
        anteriores.setEnabled(disponible);
        anteriores.setText(estado == HistorialPeso.Estado.CARGANDO
                ? R.string.peso_cargando : R.string.peso_anteriores);

        int mensaje = 0;
        switch (estado) {
            case CARGANDO: mensaje = R.string.peso_cargando; break;
            case GUARDANDO: mensaje = R.string.peso_guardando; break;
            case SIN_PERMISO: mensaje = R.string.peso_sin_permiso; break;
            case ERROR_LECTURA: mensaje = R.string.peso_error_lectura; break;
            case ERROR_ENVIO: mensaje = R.string.peso_error_envio; break;
            case PENDIENTE: mensaje = R.string.peso_pendiente; break;
            case LISTO:
                if (historial.registros.isEmpty()) mensaje = R.string.peso_vacio;
                break;
        }
        if (mensaje != 0) aviso.setText(mensaje);
        aviso.setVisibility(mensaje == 0 ? View.GONE : View.VISIBLE);
        mostrarResumen(historial.registros);
        filas.notifyDataSetChanged();
    }

    private void mostrarResumen(List<RegistroPeso> registros) {
        int cantidad = registros.size();
        cabecera.findViewById(R.id.resumenPeso).setVisibility(cantidad > 0 ? View.VISIBLE : View.GONE);
        cabecera.findViewById(R.id.tituloHistorial).setVisibility(cantidad > 0 ? View.VISIBLE : View.GONE);
        cabecera.findViewById(R.id.panelGrafica).setVisibility(cantidad > 1 ? View.VISIBLE : View.GONE);
        if (cantidad == 0) return;

        RegistroPeso ultimo = registros.get(0);
        TextView valor = cabecera.findViewById(R.id.ultimoPeso);
        TextView dia = cabecera.findViewById(R.id.fechaPeso);
        TextView cambio = cabecera.findViewById(R.id.diferenciaPeso);
        valor.setText(getString(R.string.peso_en_kg, RegistroPeso.kilos(ultimo.gramos)));
        dia.setText(fecha.format(new Date(ultimo.fechaMillis)));
        if (cantidad == 1) {
            cambio.setText(R.string.peso_falta_otro);
            return;
        }
        RegistroPeso anterior = registros.get(1);
        cambio.setText(ultimo.gramos == anterior.gramos ? getString(R.string.peso_sin_cambios)
                : getString(R.string.peso_diferencia, ultimo.diferencia(anterior)));
        int limite = Math.min(cantidad, HistorialPeso.PAGINA);
        TextView periodo = cabecera.findViewById(R.id.periodoGrafica);
        periodo.setText(getString(R.string.peso_periodo, limite));
        GraficaPeso grafica = cabecera.findViewById(R.id.graficaPeso);
        grafica.mostrar(registros.subList(0, limite));
    }

    // Al cambiar de cuenta nunca se reutiliza el historial de la anterior.
    private boolean comprobarSesion() {
        if (historial.esTitular()) return true;
        cerrar();
        return false;
    }

    private void cerrar() {
        if (lista != null) lista.setVisibility(View.GONE);
        if (!isFinishing()) {
            Toast.makeText(this, R.string.peso_sesion, Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (comprobarSesion()) FirebaseAuth.getInstance().addAuthStateListener(cambioSesion);
    }

    @Override
    protected void onStop() {
        FirebaseAuth.getInstance().removeAuthStateListener(cambioSesion);
        if (peso != null && !historial.guardado) historial.borrador = peso.getText().toString();
        super.onStop();
    }
}
