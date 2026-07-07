package com.example.smt;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

public class LoginActivity extends AppCompatActivity {

    private TextInputEditText etCardEn;
    private TextInputEditText etMachine;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        etCardEn = findViewById(R.id.etCardEn);
        etMachine = findViewById(R.id.etMachine);
        MaterialButton btnLogin = findViewById(R.id.btnLogin);

        btnLogin.setOnClickListener(v -> attemptLogin());
    }

    private void attemptLogin() {
        String cardEn = etCardEn.getText() == null ? "" : etCardEn.getText().toString().trim();
        String machine = etMachine.getText() == null ? "" : etMachine.getText().toString().trim();

        if (TextUtils.isEmpty(cardEn) || TextUtils.isEmpty(machine)) {
            Toast.makeText(this, "Please enter Card EN and Machine", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(LoginActivity.this, DashboardActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        intent.putExtra("cardEn", cardEn);
        intent.putExtra("machine", machine);
        startActivity(intent);
        finish();
    }
}
