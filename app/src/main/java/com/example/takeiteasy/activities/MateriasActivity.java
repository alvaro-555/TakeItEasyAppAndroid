package com.example.takeiteasy.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.example.takeiteasy.R;
import com.example.takeiteasy.model.InicioSesion.Usuario;
import com.example.takeiteasy.model.Materia.Materia;
import com.example.takeiteasy.model.Persona.*;
import com.example.takeiteasy.Servicio.ListaEnlazada.*;
import com.example.takeiteasy.storage.DataManager;
import com.example.takeiteasy.Servicio.StatusBarUtils;

public class MateriasActivity extends AppCompatActivity {
    private LinearLayout containerMateriasList;
    private DataManager dataManager;
    private Estudiante estudiante;
    private String[] iconos = {"📗", "💻", "📐", "📖", "🔬", "📊", "🎨", "🏛️"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_materias);
        StatusBarUtils.applyStatusBarPadding(this, findViewById(R.id.headerBar));

        dataManager = new DataManager(this);
        containerMateriasList = findViewById(R.id.containerMateriasList);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.fabAddMateria).setOnClickListener(v -> showAddMateriaDialog());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadMaterias();
    }

    private void loadMaterias() {
        Usuario u = dataManager.getLoggedUsuario();
        if (u == null) { finish(); return; }
        estudiante = (Estudiante) u.getPersona();
        containerMateriasList.removeAllViews();

        ListaEnlazada<Materia> materias = estudiante.getMateriasCursando();
        if (materias == null || materias.getCabeza() == null) {
            TextView tv = new TextView(this);
            tv.setText("Sin materias aún. Toca + para agregar.");
            tv.setTextColor(0xFFAAAAAA);
            tv.setTextSize(15);
            tv.setPadding(0, 20, 0, 0);
            containerMateriasList.addView(tv);
            return;
        }

        int idx = 0;
        Nodo<Materia> n = materias.getCabeza();
        while (n != null) {
            Materia m = n.getDato();
            View card = getLayoutInflater().inflate(R.layout.item_materia, containerMateriasList, false);
            ((TextView) card.findViewById(R.id.tvMateriaIcono)).setText(iconos[idx % iconos.length]);
            ((TextView) card.findViewById(R.id.tvMateriaName)).setText(m.getNombre());
            String horTexto = (m.getHorario() != null && !m.getHorario().isEmpty())
                    ? "⏰ " + m.getHorario() : "Sin horario";
            ((TextView) card.findViewById(R.id.tvHorario)).setText(horTexto);

            final Materia mRef = m;
            card.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setTitle("Eliminar materia")
                        .setMessage("¿Eliminar " + mRef.getNombre() + "?")
                        .setPositiveButton("Eliminar", (d, w) -> {
                            ListaEnlazada<Materia> nueva = new ListaEnlazada<>();
                            Nodo<Materia> tmp = estudiante.getMateriasCursando().getCabeza();
                            while (tmp != null) {
                                if (tmp.getDato() != mRef) nueva.agregar(tmp.getDato());
                                tmp = tmp.getSiguiente();
                            }
                            estudiante.setMateriasCursando(nueva);
                            dataManager.updateLoggedEstudiante(estudiante);
                            loadMaterias();
                        })
                        .setNegativeButton("Cancelar", null).show();
                return true;
            });

            containerMateriasList.addView(card);
            n = n.getSiguiente();
            idx++;
        }
    }

    private void showAddMateriaDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_materia, null);
        EditText etNombre = dialogView.findViewById(R.id.etNombreMateria);
        EditText etHorario = dialogView.findViewById(R.id.etHorarioMateria);
        EditText etProfesor = dialogView.findViewById(R.id.etProfesor);
        Button btnCancelar = dialogView.findViewById(R.id.btnCancelar);
        Button btnAgregar = dialogView.findViewById(R.id.btnAgregarMateria);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();
        if (dialog.getWindow() != null)
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);

        btnCancelar.setOnClickListener(v -> dialog.dismiss());
        btnAgregar.setOnClickListener(v -> {
            String nombre = etNombre.getText().toString().trim();
            String horario = etHorario.getText().toString().trim();
            String prof = etProfesor.getText().toString().trim();
            if (nombre.isEmpty()) {
                Toast.makeText(this, "El nombre es obligatorio", Toast.LENGTH_SHORT).show();
                return;
            }
            Profesor profesor = new Profesor();
            profesor.setNombres(prof.isEmpty() ? "Sin asignar" : prof);
            Materia m = new Materia(nombre, horario.isEmpty() ? "Sin horario" : horario, profesor);
            if (estudiante.getMateriasCursando() == null)
                estudiante.setMateriasCursando(new ListaEnlazada<>());
            estudiante.getMateriasCursando().agregar(m);
            dataManager.updateLoggedEstudiante(estudiante);
            Toast.makeText(this, "Materia agregada", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            loadMaterias();
        });
        dialog.show();
    }
}
