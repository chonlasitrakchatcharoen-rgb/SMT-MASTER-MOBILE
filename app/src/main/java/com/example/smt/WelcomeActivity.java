package com.example.smt;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

/**
 * Second screen after the splash branding. Presents the hero panel and routes
 * the operator into the login flow. Reached via SplashActivity (launcher).
 */
public class WelcomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_welcome);

        MaterialButton btnLogin = findViewById(R.id.btnLogin);
        btnLogin.setOnClickListener(v ->
                startActivity(new Intent(WelcomeActivity.this, LoginActivity.class)));

        // Settings — placeholder until the settings screen exists.
        MaterialButton btnSettings = findViewById(R.id.btnSignUp);
        btnSettings.setOnClickListener(v ->
                Toast.makeText(this, "Settings screen coming soon", Toast.LENGTH_SHORT).show());
    }
}
