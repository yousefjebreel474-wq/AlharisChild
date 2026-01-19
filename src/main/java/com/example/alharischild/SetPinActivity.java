package com.example.alharischild;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class SetPinActivity extends AppCompatActivity {

    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (sessionManager.hasPin()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_set_pin);

        EditText pinInput = findViewById(R.id.pinInput);
        EditText confirmPinInput = findViewById(R.id.confirmPinInput);
        Button saveBtn = findViewById(R.id.savePinBtn);

        saveBtn.setOnClickListener(v -> {

            String pin = pinInput.getText().toString().trim();
            String confirmPin = confirmPinInput.getText().toString().trim();

            if (pin.isEmpty() || confirmPin.isEmpty()) {
                Toast.makeText(this,
                        "Enter PIN in both fields",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            if (!pin.matches("\\d{4}")) {
                Toast.makeText(this,
                        "PIN must be exactly 4 digits",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            if (!pin.equals(confirmPin)) {
                Toast.makeText(this,
                        "PINs do not match",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            sessionManager.savePin(pin);

            Toast.makeText(this,
                    "PIN saved successfully",
                    Toast.LENGTH_SHORT).show();

            startActivity(new Intent(this, MainActivity.class));
            finishAffinity();
        });
    }
}
