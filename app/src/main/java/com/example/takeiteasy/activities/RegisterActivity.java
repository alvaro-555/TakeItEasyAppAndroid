package com.example.takeiteasy.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.example.takeiteasy.R;
import com.example.takeiteasy.model.InicioSesion.Usuario;
import com.example.takeiteasy.model.Persona.*;
import com.example.takeiteasy.storage.DataManager;
import java.util.List;

public class RegisterActivity extends AppCompatActivity {
    private EditText etNombres, etApellidos, etCorreo, etCarrera, etSemestre, etEdad, etUsername, etPassword;
    private Button btnRegister;
    private TextView tvGoLogin;
    private DataManager dataManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        dataManager = new DataManager(this);

        etNombres = findViewById(R.id.etNombres);
        etApellidos = findViewById(R.id.etApellidos);
        etCorreo = findViewById(R.id.etCorreo);
        etCarrera = findViewById(R.id.etCarrera);
        etSemestre = findViewById(R.id.etSemestre);
        etEdad = findViewById(R.id.etEdad);
        etUsername = findViewById(R.id.etUsernameReg);
        etPassword = findViewById(R.id.etPasswordReg);
        btnRegister = findViewById(R.id.btnRegister);
        tvGoLogin = findViewById(R.id.tvGoLogin);

        btnRegister.setOnClickListener(v -> {
            String nombres = etNombres.getText().toString().trim();
            String apellidos = etApellidos.getText().toString().trim();
            String correo = etCorreo.getText().toString().trim();
            String carrera = etCarrera.getText().toString().trim();
            String semestreStr = etSemestre.getText().toString().trim();
            String edadStr = etEdad.getText().toString().trim();
            String username = etUsername.getText().toString().trim();
            String password = etPassword.getText().toString().trim();

            if (nombres.isEmpty() || apellidos.isEmpty() || correo.isEmpty() ||
                    carrera.isEmpty() || semestreStr.isEmpty() || username.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Completa todos los campos obligatorios", Toast.LENGTH_SHORT).show();
                return;
            }

            List<Usuario> usuarios = dataManager.getUsuarios();
            for (Usuario u : usuarios) {
                if (u.getUsername().equals(username)) {
                    Toast.makeText(this, "El usuario ya existe", Toast.LENGTH_SHORT).show();
                    return;
                }
            }

            Estudiante est = new Estudiante();
            est.setNombres(nombres);
            est.setApellidos(apellidos);
            est.setCorreoElectronico(correo);
            est.setCarrera(carrera);
            try { est.setSemestre(Integer.parseInt(semestreStr)); } catch (Exception e) { est.setSemestre(1); }
            try { est.setEdad(Integer.parseInt(edadStr)); } catch (Exception e) { est.setEdad(18); }

            Usuario nuevo = new Usuario(username, password, est);
            usuarios.add(nuevo);
            dataManager.saveUsuarios(usuarios);
            dataManager.saveLoggedUsername(username);

            Toast.makeText(this, "¡Cuenta creada! Bienvenido/a " + nombres, Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, HomeActivity.class));
            finish();
        });

        tvGoLogin.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }
}
