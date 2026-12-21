package com.abencar.benimax;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

// El diálogo mantiene viva la pantalla de origen, incluido el descanso del entrenamiento.
final class ReproductorYoutube extends Dialog {
    private final WebView web;
    private final FrameLayout marco;
    private final Runnable limite = this::error;
    private View completa;
    private WebChromeClient.CustomViewCallback salida;

    ReproductorYoutube(Activity pantalla, EjercicioCatalogo ejercicio) {
        super(pantalla, android.R.style.Theme_Material_NoActionBar);
        setContentView(R.layout.video_youtube);
        marco = findViewById(R.id.marcoVideo);
        web = findViewById(R.id.webVideo);
        ((TextView) findViewById(R.id.tituloVideo)).setText(ejercicio.nombre);
        findViewById(R.id.cerrarVideo).setOnClickListener(v -> dismiss());
        findViewById(R.id.abrirYoutube).setOnClickListener(v -> {
            try {
                pantalla.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(ejercicio.youtube)));
                dismiss();
            } catch (ActivityNotFoundException | SecurityException error) {
                Toast.makeText(pantalla, R.string.video_error, Toast.LENGTH_LONG).show();
            }
        });
        setOnKeyListener((d, tecla, evento) -> {
            if (tecla != KeyEvent.KEYCODE_BACK || completa == null) return false;
            if (evento.getAction() == KeyEvent.ACTION_UP) volver();
            return true;
        });
        setOnDismissListener(d -> {
            volver();
            web.removeCallbacks(limite);
            ((ViewGroup) web.getParent()).removeView(web);
            web.destroy();
        });
        configurarWeb();
        // La URL base proporciona el Referer de la aplicación que exige YouTube.
        String origen = "https://" + pantalla.getPackageName().toLowerCase(Locale.ROOT);
        String html = pantalla.getString(R.string.pagina_youtube, ejercicio.idYoutube(), origen);
        web.loadDataWithBaseURL(origen + "/", html, "text/html", "UTF-8", null);
        web.postDelayed(limite, 25000);
    }

    private void configurarWeb() {
        WebSettings ajustes = web.getSettings();
        ajustes.setJavaScriptEnabled(true);
        ajustes.setDomStorageEnabled(true);
        ajustes.setAllowFileAccess(false);
        ajustes.setAllowContentAccess(false);
        ajustes.setMediaPlaybackRequiresUserGesture(false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView vista, WebResourceRequest peticion) {
                return peticion.isForMainFrame();
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onReceivedTitle(WebView vista, String titulo) {
                if ("listo".equals(titulo)) web.removeCallbacks(limite);
                if (titulo != null && titulo.startsWith("fallo:")) error();
            }

            @Override public void onShowCustomView(View vista, CustomViewCallback callback) {
                if (completa != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                completa = vista;
                salida = callback;
                marco.addView(vista, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
                vista.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            }

            @Override public void onHideCustomView() {
                volver();
            }
        });
    }

    private void volver() {
        if (completa == null) return;
        completa.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        marco.removeView(completa);
        completa = null;
        salida.onCustomViewHidden();
    }

    private void error() {
        if (!isShowing()) return;
        volver();
        web.removeCallbacks(limite);
        web.stopLoading();
        web.loadUrl("about:blank");
        web.onPause();
        web.setVisibility(View.GONE);
        findViewById(R.id.errorVideo).setVisibility(View.VISIBLE);
        findViewById(R.id.abrirYoutube).setVisibility(View.VISIBLE);
    }
}
