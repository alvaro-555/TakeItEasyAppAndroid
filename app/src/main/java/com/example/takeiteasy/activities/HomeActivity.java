package com.example.takeiteasy.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.text.InputType;
import androidx.core.widget.CompoundButtonCompat;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.example.takeiteasy.R;
import com.example.takeiteasy.model.Actividad.*;
import com.example.takeiteasy.model.InicioSesion.Usuario;
import com.example.takeiteasy.model.Materia.Materia;
import com.example.takeiteasy.model.Persona.*;
import com.example.takeiteasy.Servicio.ListaEnlazada.*;
import com.example.takeiteasy.storage.DataManager;
import com.example.takeiteasy.Servicio.StatusBarUtils;
import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Paint;
import android.os.Build;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.text.SimpleDateFormat;
import java.util.*;
import com.example.takeiteasy.Servicio.NotificationHelper;

public class HomeActivity extends AppCompatActivity {
    private LinearLayout containerMaterias;
    private TextView tvGreeting, tvDate;
    private DataManager dataManager;
    private Estudiante estudiante;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        dataManager = new DataManager(this);
        containerMaterias = findViewById(R.id.containerMaterias);
        tvGreeting = findViewById(R.id.tvGreeting);
        tvDate = findViewById(R.id.tvDate);

        // Ajustar header para no solapar barra de notificaciones
        StatusBarUtils.applyStatusBarPadding(this, findViewById(R.id.headerBar));

        // Canal de notificaciones (necesario desde Android 8)
        NotificationHelper.crearCanal(this);

        // Pedir permiso de notificaciones en Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }

        // Navigation
        findViewById(R.id.navRecordatorios).setOnClickListener(v ->
                startActivity(new Intent(this, RecordatoriosActivity.class)));
        findViewById(R.id.navProgreso).setOnClickListener(v ->
                startActivity(new Intent(this, ProgresoActivity.class)));
        findViewById(R.id.navCalendario).setOnClickListener(v ->
                startActivity(new Intent(this, CalendarioActivity.class)));
        findViewById(R.id.navMaterias).setOnClickListener(v ->
                startActivity(new Intent(this, MateriasActivity.class)));

        // FAB -> nueva tarea
        findViewById(R.id.fabAdd).setOnClickListener(v ->
                startActivity(new Intent(this, NuevaTareaActivity.class)));

        // Botón perfil 👤 -> muestra info de usuario y opción de cerrar sesión
        findViewById(R.id.btnPerfil).setOnClickListener(v -> mostrarDialogoPerfil());

        // Long-press en perfil → menú de notificaciones
        View btnPerfil = findViewById(R.id.btnPerfil);
        if (btnPerfil != null) {
            btnPerfil.setOnLongClickListener(v -> {
                mostrarMenuNotificaciones();
                return true;
            });
        }
    }

    private void mostrarMenuNotificaciones() {
        String[] opciones = {
            "🔔 Enviar notificación de prueba",
            "⏱️ Configurar frecuencia de recordatorios"
        };
        new android.app.AlertDialog.Builder(this)
            .setTitle("Notificaciones")
            .setItems(opciones, (d, which) -> {
                if (which == 0) {
                    NotificationHelper.dispararNotificacionPrueba(this, estudiante);
                    Toast.makeText(this, "🔔 Notificación de prueba en ~2s", Toast.LENGTH_SHORT).show();
                } else {
                    mostrarDialogoIntervalo();
                }
            })
            .show();
    }

    private void mostrarDialogoIntervalo() {
        int intervaloActual = NotificationHelper.obtenerIntervalo(this);
        int seleccionado = 1; // default 30 min
        for (int i = 0; i < NotificationHelper.INTERVALOS.length; i++) {
            if (NotificationHelper.INTERVALOS[i] == intervaloActual) {
                seleccionado = i;
                break;
            }
        }
        final int[] sel = {seleccionado};
        new android.app.AlertDialog.Builder(this)
            .setTitle("⏱️ Frecuencia de recordatorios")
            .setSingleChoiceItems(NotificationHelper.INTERVALOS_LABEL, seleccionado, (d, which) -> {
                sel[0] = which;
            })
            .setPositiveButton("Guardar", (d, w) -> {
                int minutos = NotificationHelper.INTERVALOS[sel[0]];
                NotificationHelper.guardarIntervalo(this, minutos);
                Toast.makeText(this,
                    "Recordatorios cada " + NotificationHelper.INTERVALOS_LABEL[sel[0]],
                    Toast.LENGTH_SHORT).show();
                NotificationHelper.programarAlarmas(this, estudiante);
            })
            .setNegativeButton("Cancelar", null)
            .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData();
    }

    private void loadData() {
        Usuario u = dataManager.getLoggedUsuario();
        if (u == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        estudiante = (Estudiante) u.getPersona();

        // Greeting
        tvGreeting.setText("Hola, " + estudiante.getNombres() + " 👋");

        // Date
        SimpleDateFormat sdf = new SimpleDateFormat("d 'de' MMMM yyyy", new Locale("es", "CO"));
        tvDate.setText("📅 " + sdf.format(new Date()));

        // Materias
        containerMaterias.removeAllViews();
        ListaEnlazada<Materia> materias = estudiante.getMateriasCursando();
        if (materias == null || materias.getCabeza() == null) {
            TextView tv = new TextView(this);
            tv.setText("Sin materias. Agrega una desde 📚 Materias");
            tv.setTextColor(0xFFAAAAAA);
            tv.setTextSize(14);
            containerMaterias.addView(tv);
            return;
        }

        String[] iconos = {"📗", "💻", "📐", "📖", "🔬", "📊", "🎨", "🏛️"};
        int idx = 0;
        Nodo<Materia> nM = materias.getCabeza();
        while (nM != null) {
            Materia m = nM.getDato();
            View card = getLayoutInflater().inflate(R.layout.item_materia_home, containerMaterias, false);
            TextView tvIcon = card.findViewById(R.id.tvMateriaIcon);
            TextView tvNombre = card.findViewById(R.id.tvMateriaNombre);
            LinearLayout containerActs = card.findViewById(R.id.containerActividades);

            tvIcon.setText(iconos[idx % iconos.length]);
            tvNombre.setText(m.getNombre());
            idx++;

            // Actividades de esta materia
            if (m.getActividades() != null) {
                Nodo<Actividad> nA = m.getActividades().getCabeza();
                while (nA != null) {
                    Actividad a = nA.getDato();
                    View itemAct = getLayoutInflater().inflate(R.layout.item_actividad_home, containerActs, false);
                    CheckBox cb = itemAct.findViewById(R.id.cbActividadDone);
                    TextView tvActNombre = itemAct.findViewById(R.id.tvActividadNombre);
                    TextView tvActFecha  = itemAct.findViewById(R.id.tvActividadFecha);
                    TextView tvActTipo   = itemAct.findViewById(R.id.tvActividadTipo);
                    TextView tvActNota   = itemAct.findViewById(R.id.tvActividadNota);

                    String tipoLabel = (a instanceof Parcial) ? "Parcial" :
                            (a instanceof Quiz) ? "Quiz" : "Taller";
                    String desc = (a instanceof Taller && ((Taller) a).getDescripcion() != null
                            && !((Taller) a).getDescripcion().isEmpty())
                            ? ((Taller) a).getDescripcion() : tipoLabel;

                    tvActNombre.setText(desc);
                    tvActFecha.setText("📅 " + a.getFechaEntrega());

                    // Badge de tipo con color
                    tvActTipo.setText(tipoLabel);
                    int badgeBg = (a instanceof Parcial) ? R.drawable.badge_parcial :
                                  (a instanceof Quiz)    ? R.drawable.badge_quiz : R.drawable.badge_taller;
                    tvActTipo.setBackgroundResource(badgeBg);

                    // Asignar listener ANTES de setChecked para evitar disparo doble
                    final Actividad actRef = a;
                    final Materia mRef = m;

                    // Helper para actualizar apariencia según estado
                    Runnable updateApariencia = () -> {
                        boolean done = "C".equals(actRef.getEstado());
                        if (done) {
                            tvActNombre.setPaintFlags(tvActNombre.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                            tvActNombre.setTextColor(0xFF888888);
                            tvActFecha.setTextColor(0xFF666666);
                            CompoundButtonCompat.setButtonTintList(cb, android.content.res.ColorStateList.valueOf(0xFF4CAF50));
                        } else {
                            tvActNombre.setPaintFlags(tvActNombre.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
                            tvActNombre.setTextColor(0xFFFFFFFF);
                            tvActFecha.setTextColor(0xFFAAAAAA);
                            CompoundButtonCompat.setButtonTintList(cb, android.content.res.ColorStateList.valueOf(0xFF00BCD4));
                        }
                        // Mostrar nota si fue ingresada
                        if (actRef.getCalificacion() > 0) {
                            String notaStr = actRef.getCalificacion() == (int) actRef.getCalificacion()
                                    ? String.valueOf((int) actRef.getCalificacion())
                                    : String.valueOf(actRef.getCalificacion());
                            tvActNota.setText("⭐ " + notaStr + " / 5.0");
                            tvActNota.setVisibility(android.view.View.VISIBLE);
                            // Color según aprobación (≥3.0)
                            tvActNota.setTextColor(actRef.getCalificacion() >= 3.0 ? 0xFF4CAF50 : 0xFFF44336);
                        } else {
                            tvActNota.setVisibility(android.view.View.GONE);
                        }
                    };

                    cb.setOnCheckedChangeListener(null);
                    cb.setChecked("C".equals(a.getEstado()));
                    updateApariencia.run();

                    cb.setOnCheckedChangeListener((btn, checked) -> {
                        actRef.setEstado(checked ? "C" : "P");
                        dataManager.updateLoggedEstudiante(estudiante);
                        updateApariencia.run();
                        // Re-programar alarmas al cambiar estado
                        NotificationHelper.programarAlarmas(HomeActivity.this, estudiante);
                    });

                    containerActs.addView(itemAct);

                    // Long-press -> ingresar calificación
                    final View itemActFinal = itemAct;
                    itemActFinal.setOnLongClickListener(v -> {
                        mostrarDialogoNota(actRef, tvActNombre, tvActFecha);
                        return true;
                    });

                    nA = nA.getSiguiente();
                }
            }

            containerMaterias.addView(card);
            nM = nM.getSiguiente();
        }

        // Programar alarmas para actividades pendientes
        NotificationHelper.programarAlarmas(this, estudiante);
    }

    private void mostrarDialogoNota(
            com.example.takeiteasy.model.Actividad.Actividad act,
            TextView tvNombre,
            TextView tvFecha) {

        // Input: número decimal 0.0 - 5.0
        EditText etNota = new EditText(this);
        etNota.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etNota.setHint("0.0 – 5.0");
        etNota.setTextColor(0xFFFFFFFF);
        etNota.setHintTextColor(0xFF888888);
        etNota.setPadding(32, 24, 32, 24);
        if (act.getCalificacion() > 0) {
            etNota.setText(String.valueOf(act.getCalificacion()));
        }

        String tipo = (act instanceof com.example.takeiteasy.model.Actividad.Parcial) ? "Parcial" :
                      (act instanceof com.example.takeiteasy.model.Actividad.Quiz) ? "Quiz" : "Taller";

        new android.app.AlertDialog.Builder(this)
                .setTitle("📝 Nota de " + tipo)
                .setMessage("Ingresa la calificación obtenida (escala 0.0 – 5.0)")
                .setView(etNota)
                .setPositiveButton("Guardar", (d, w) -> {
                    String raw = etNota.getText().toString().trim().replace(",", ".");
                    if (raw.isEmpty()) return;
                    try {
                        double nota = Double.parseDouble(raw);
                        if (nota < 0 || nota > 5) {
                            Toast.makeText(this, "La nota debe estar entre 0.0 y 5.0", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        act.setCalificacion(nota);
                        // Si tiene nota, marcar como completada automáticamente
                        if (!"C".equals(act.getEstado())) {
                            act.setEstado("C");
                        }
                        dataManager.updateLoggedEstudiante(estudiante);
                        // Refrescar la pantalla para mostrar el tachado
                        loadData();
                        Toast.makeText(this, "Nota guardada: " + nota, Toast.LENGTH_SHORT).show();
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, "Número inválido", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void mostrarDialogoPerfil() {
        if (estudiante == null) return;
        String info = "👤 " + estudiante.getNombres() + " " + estudiante.getApellidos() + "\n"
                + "📧 " + estudiante.getCorreo() + "\n"
                + "🎓 " + (estudiante.getCarrera() != null ? estudiante.getCarrera() : "—") + "\n"
                + "📅 Semestre " + estudiante.getSemestre() + "\n"
                + "🪪 " + estudiante.getIdentificacion();

        new AlertDialog.Builder(this)
                .setTitle("Mi perfil")
                .setMessage(info)
                .setPositiveButton("Cerrar sesión", (d, w) -> {
                    dataManager.clearLoggedUser();
                    startActivity(new Intent(this, LoginActivity.class));
                    finish();
                })
                .setNegativeButton("Volver", null)
                .show();
    }

}