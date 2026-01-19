package com.example.alharischild;

import android.app.AlertDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.VpnService;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

public class MainActivity extends AppCompatActivity {

    private static final String PREF_NAME = "alharis_settings";
    private static final String KEY_PROTECTION = "protection_enabled";
    private static final int VPN_REQUEST_CODE = 100;

    private TextView statusText;
    private Button enableBtn;
    private Button disableBtn;
    private Button allowRemoveBtn;
    private Button demoBtn;

    private SharedPreferences prefs;
    private SessionManager session;

    private DevicePolicyManager dpm;
    private ComponentName adminComponent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        session = new SessionManager(this);
        prefs = getSharedPreferences(PREF_NAME, MODE_PRIVATE);

        statusText = findViewById(R.id.statusText);
        enableBtn = findViewById(R.id.enableBtn);
        disableBtn = findViewById(R.id.disableBtn);
        allowRemoveBtn = findViewById(R.id.allowRemoveBtn);
        demoBtn = findViewById(R.id.demoBtn);

        setupDeviceAdmin();
        updateStatus();

        if (!session.hasChildId()) {
            statusText.post(this::promptChildId);
        }

        enableBtn.setOnClickListener(v -> onEnableClicked());
        disableBtn.setOnClickListener(v -> showPinDialog(this::stopVpn));
        allowRemoveBtn.setOnClickListener(v ->
                showPinDialog(this::disableAdmin));

        // زر الديمو
        demoBtn.setOnClickListener(v ->
                startActivity(new Intent(this, DemoBrowserActivity.class))
        );
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!dpm.isAdminActive(adminComponent)) {
            Toast.makeText(this,
                    "Device admin is required",
                    Toast.LENGTH_LONG).show();
            finishAffinity();
        }
        updateStatus();
    }

    private void setupDeviceAdmin() {
        dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        adminComponent = new ComponentName(this, MyDeviceAdminReceiver.class);

        if (!dpm.isAdminActive(adminComponent)) {
            Intent intent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent);
            intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Device admin is required to prevent uninstallation.");
            startActivity(intent);
        }
    }

    private void disableAdmin() {
        if (dpm.isAdminActive(adminComponent)) {
            dpm.removeActiveAdmin(adminComponent);
            Toast.makeText(this,
                    "Admin disabled. You can uninstall now.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void onEnableClicked() {
        if (!session.hasChildId()) {
            promptChildId();
            return;
        }

        if (isProtectionEnabled()) {
            Toast.makeText(this,
                    "Protection already active",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        Intent vpnIntent = VpnService.prepare(this);
        if (vpnIntent != null) {
            startActivityForResult(vpnIntent, VPN_REQUEST_CODE);
        } else {
            startVpn();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == VPN_REQUEST_CODE && resultCode == RESULT_OK) {
            startVpn();
        }
    }

    private void startVpn() {
        ContextCompat.startForegroundService(
                this,
                new Intent(this, MyVpnService.class)
        );
        setProtection(true);
        updateStatus();
        Toast.makeText(this,
                "Protection enabled",
                Toast.LENGTH_SHORT).show();
    }

    private void stopVpn() {
        stopService(new Intent(this, MyVpnService.class));
        setProtection(false);
        updateStatus();
        Toast.makeText(this,
                "Protection disabled",
                Toast.LENGTH_SHORT).show();
    }

    private void showPinDialog(Runnable action) {
        EditText pinInput = new EditText(this);
        pinInput.setInputType(
                android.text.InputType.TYPE_CLASS_NUMBER |
                        android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        );

        new AlertDialog.Builder(this)
                .setTitle("Enter Parent PIN")
                .setView(pinInput)
                .setCancelable(false)
                .setPositiveButton("Confirm", (d, w) -> {
                    if (session.checkPin(pinInput.getText().toString())) {
                        action.run();
                    } else {
                        Toast.makeText(this,
                                "Wrong PIN",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void promptChildId() {
        EditText input = new EditText(this);
        input.setHint("Enter Child ID");
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        new AlertDialog.Builder(this)
                .setTitle("Child Device Setup")
                .setMessage("Enter the child_id from the parent app.")
                .setView(input)
                .setCancelable(false)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        int id = Integer.parseInt(input.getText().toString().trim());
                        if (id <= 0) throw new Exception();
                        session.saveChildId(id);
                        Toast.makeText(this,
                                "Child ID saved",
                                Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this,
                                "Invalid Child ID",
                                Toast.LENGTH_SHORT).show();
                        promptChildId();
                    }
                })
                .show();
    }

    private void setProtection(boolean enabled) {
        prefs.edit().putBoolean(KEY_PROTECTION, enabled).apply();
    }

    private boolean isProtectionEnabled() {
        return prefs.getBoolean(KEY_PROTECTION, false);
    }

    private void updateStatus() {
        boolean active = isProtectionEnabled();
        statusText.setText(
                active ? "Protection Status: ACTIVE"
                        : "Protection Status: INACTIVE"
        );
        enableBtn.setEnabled(!active);
        disableBtn.setEnabled(active);

        if (active) {
            statusText.setTextColor(
                    ContextCompat.getColor(this, R.color.status_active)
            );
        } else {
            statusText.setTextColor(
                    ContextCompat.getColor(this, R.color.status_inactive)
            );
        }
    }
}
