package com.example.takeiteasy.Servicio;

import android.app.Activity;
import android.view.View;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Aplica el padding de la status bar al header para que no se solape
 * con la barra de notificaciones del celular.
 *
 * Necesario desde Android 15 (targetSdk 35) donde edge-to-edge es automático.
 */
public class StatusBarUtils {

    /**
     * Llama esto en onCreate(), después de setContentView().
     * @param activity  la actividad actual
     * @param headerView la barra de título/header que contiene el botón de volver
     */
    public static void applyStatusBarPadding(Activity activity, View headerView) {
        if (headerView == null) return;

        // Guardamos el paddingBottom original para no pisarlo
        final int originalPaddingLeft   = headerView.getPaddingLeft();
        final int originalPaddingRight  = headerView.getPaddingRight();
        final int originalPaddingBottom = headerView.getPaddingBottom();
        // Altura base del header (56dp en mdpi = 56 * density)
        final int baseHeightPx = Math.round(56 * activity.getResources().getDisplayMetrics().density);

        ViewCompat.setOnApplyWindowInsetsListener(headerView, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
            int statusBarHeight = insets.top;

            // Ajustar padding top para empujar contenido debajo de la status bar
            v.setPadding(
                    originalPaddingLeft,
                    statusBarHeight,
                    originalPaddingRight,
                    originalPaddingBottom
            );

            // Ajustar el alto del header para que abarque la status bar + 56dp de barra
            android.view.ViewGroup.LayoutParams lp = v.getLayoutParams();
            lp.height = baseHeightPx + statusBarHeight;
            v.setLayoutParams(lp);

            return windowInsets; // Pasar insets sin consumir para que hijos también los reciban
        });
    }
}
