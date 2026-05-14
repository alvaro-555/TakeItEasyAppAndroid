package com.example.takeiteasy.activities;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.example.takeiteasy.R;
import com.example.takeiteasy.model.Actividad.*;
import com.example.takeiteasy.model.InicioSesion.Usuario;
import com.example.takeiteasy.model.Materia.Materia;
import com.example.takeiteasy.model.Persona.Estudiante;
import com.example.takeiteasy.Servicio.ListaEnlazada.*;
import com.example.takeiteasy.storage.DataManager;
import com.example.takeiteasy.Servicio.StatusBarUtils;
import java.util.*;

public class NuevaTareaActivity extends AppCompatActivity {
    private EditText etNombre, etFecha, etHora, etDescripcion;
    private Spinner spinnerMateria, spinnerTipo;
    private RadioButton rbAlta, rbMedia, rbBaja;
    private Button btnGuardar;
    private DataManager dataManager;
    private Estudiante estudiante;
    private List<Materia> listaMaterias = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nueva_tarea);
        StatusBarUtils.applyStatusBarPadding(this, findViewById(R.id.headerBar));

        dataManager = new DataManager(this);
        etNombre = findViewById(R.id.etNombreTarea);
        etFecha = findViewById(R.id.etFecha);
        etHora = findViewById(R.id.etHora);
        etDescripcion = findViewById(R.id.etDescripcion);
        spinnerMateria = findViewById(R.id.spinnerMateria);
        spinnerTipo = findViewById(R.id.spinnerTipo);
        rbAlta = findViewById(R.id.rbAlta);
        rbMedia = findViewById(R.id.rbMedia);
        rbBaja = findViewById(R.id.rbBaja);
        btnGuardar = findViewById(R.id.btnGuardar);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // Date picker
        etFecha.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            new DatePickerDialog(this, (view, y, m, d) -> {
                etFecha.setText(String.format("%02d/%02d/%04d", d, m + 1, y));
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        // Time picker
        etHora.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            new TimePickerDialog(this, (view, h, min) -> {
                etHora.setText(String.format("%02d:%02d", h, min));
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show();
        });

        // Tipo spinner
        ArrayAdapter<String> tipoAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, new String[]{"Taller", "Quiz", "Parcial"});
        tipoAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerTipo.setAdapter(tipoAdapter);

        // Load user
        Usuario u = dataManager.getLoggedUsuario();
        if (u == null) { finish(); return; }
        estudiante = (Estudiante) u.getPersona();

        // Materias spinner
        listaMaterias.clear();
        List<String> nombresM = new ArrayList<>();
        if (estudiante.getMateriasCursando() != null) {
            Nodo<Materia> n = estudiante.getMateriasCursando().getCabeza();
            while (n != null) {
                listaMaterias.add(n.getDato());
                nombresM.add(n.getDato().getNombre());
                n = n.getSiguiente();
            }
        }
        if (nombresM.isEmpty()) {
            Toast.makeText(this, "Primero agrega una materia", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        ArrayAdapter<String> mAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, nombresM);
        mAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerMateria.setAdapter(mAdapter);

        rbAlta.setChecked(true);

        btnGuardar.setOnClickListener(v -> guardarActividad());
    }

    private void guardarActividad() {
        String nombre = etNombre.getText().toString().trim();
        String fecha = etFecha.getText().toString().trim();
        String hora = etHora.getText().toString().trim();
        String desc = etDescripcion.getText().toString().trim();

        if (nombre.isEmpty() || fecha.isEmpty() || hora.isEmpty()) {
            Toast.makeText(this, "Nombre, fecha y hora son obligatorios", Toast.LENGTH_SHORT).show();
            return;
        }

        int importancia = rbAlta.isChecked() ? 3 : rbMedia.isChecked() ? 2 : 1;
        String tipoStr = spinnerTipo.getSelectedItem().toString();
        int materiaIdx = spinnerMateria.getSelectedItemPosition();
        Materia materia = listaMaterias.get(materiaIdx);

        Actividad actividad;
        if (tipoStr.equals("Parcial")) {
            actividad = new Parcial(0, fecha, hora, false, importancia, 0, "");
        } else if (tipoStr.equals("Quiz")) {
            actividad = new Quiz(0, fecha, hora, false, importancia, 1, 0, "");
        } else {
            actividad = new Taller(0, fecha, hora, false, importancia, "Digital", nombre + (desc.isEmpty() ? "" : ": " + desc));
        }

        materia.agregarActividad(actividad);
        dataManager.updateLoggedEstudiante(estudiante);
        Toast.makeText(this, "✅ Tarea guardada", Toast.LENGTH_SHORT).show();
        finish();
    }
}
