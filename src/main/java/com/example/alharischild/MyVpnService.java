package com.example.alharischild;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.pm.PackageManager;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;

public class MyVpnService extends VpnService {

    private static final String TAG = "MyVpnService";

    private ParcelFileDescriptor vpnInterface;
    private volatile boolean running;

    private BackendClient backendClient;
    private DomainDecisionCache cache;
    private SessionManager sessionManager;

    @SuppressLint("ForegroundServiceType")
    @Override
    public int onStartCommand(android.content.Intent intent, int flags, int startId) {

        running = true; // 🔑 مهم عند إعادة التشغيل
        startForeground(1, createNotification());

        sessionManager = new SessionManager(this);
        int childId = sessionManager.getChildId();
        if (childId <= 0) {
            Log.e(TAG, "No childId set. Stopping VPN.");
            stopSelf();
            return START_NOT_STICKY;
        }

        backendClient = new BackendClient();
        cache = new DomainDecisionCache(10 * 60 * 1000L); // 10 minutes

        Builder builder = new Builder();
        try {
            builder.setSession("AlHarisVPN")
                    .addAddress("10.0.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .addDnsServer("1.1.1.1")
                    .addDisallowedApplication(getPackageName());
        } catch (PackageManager.NameNotFoundException e) {
            Log.e(TAG, "Failed to exclude app from VPN", e);
            stopSelf();
            return START_NOT_STICKY;
        }

        try {
            vpnInterface = builder.establish();
            if (vpnInterface == null) {
                Log.e(TAG, "VPN establish returned null");
                stopSelf();
                return START_NOT_STICKY;
            }

            Thread vpnThread = new Thread(this::runVpn, "AlHaris-VPN-Thread");
            vpnThread.start();

            Log.d(TAG, "VPN Started");

        } catch (Exception e) {
            Log.e(TAG, "VPN Error", e);
            stopSelf();
        }

        return START_STICKY;
    }

    private void runVpn() {
        try (
                FileInputStream in = new FileInputStream(vpnInterface.getFileDescriptor());
                FileOutputStream out = new FileOutputStream(vpnInterface.getFileDescriptor())
        ) {
            ByteBuffer buffer = ByteBuffer.allocate(32767);
            int childId = sessionManager.getChildId();

            Log.d(TAG, "VPN loop running...");

            while (running) {
                int length = in.read(buffer.array());
                if (length <= 0) {
                    buffer.clear();
                    continue;
                }

                if (isDnsPacket(buffer.array(), length)) {
                    String domain = extractDomain(buffer.array(), length);

                    if (domain != null && !domain.isEmpty()) {
                        domain = domain.toLowerCase();
                        Log.d(TAG, "DNS captured: " + domain);

                        DomainDecision decision = cache.get(domain);
                        if (decision == null) {
                            decision = backendClient.checkDomain(childId, domain);
                            cache.put(domain, decision);
                        }

                        if (!decision.unknown && decision.blocked) {
                            Log.d(TAG, "Blocked domain: " + domain + " reason=" + decision.reason);

                            if (!cache.isReportSent(domain)) {
                                backendClient.sendReportAsync(childId, "https://" + domain);
                                cache.markReportSent(domain);
                            }

                            buffer.clear();
                            continue;
                        }
                    }
                }

                out.write(buffer.array(), 0, length);
                buffer.clear();
            }

        } catch (Exception e) {
            Log.e(TAG, "VPN loop error", e);
        }
    }

    private boolean isDnsPacket(byte[] packet, int length) {
        if (length < 28) return false;
        int protocol = packet[9] & 0xFF;
        if (protocol != 17) return false;
        int destPort = ((packet[22] & 0xFF) << 8) | (packet[23] & 0xFF);
        return destPort == 53;
    }

    private String extractDomain(byte[] packet, int length) {
        try {
            int pos = 28;
            StringBuilder domain = new StringBuilder();

            while (pos < length) {
                int len = packet[pos++] & 0xFF;
                if (len == 0) break;
                if (domain.length() > 0) domain.append(".");
                for (int i = 0; i < len && pos < length; i++) {
                    domain.append((char) packet[pos++]);
                }
            }
            return domain.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private Notification createNotification() {
        String ch = "vpn";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    ch, "VPN", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
        return new Notification.Builder(this, ch)
                .setContentTitle("Al-Haris Protection Active")
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .build();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        running = false;
        if (cache != null) cache.clear();
        try {
            if (vpnInterface != null) vpnInterface.close();
        } catch (Exception ignored) {}
        Log.d(TAG, "VPN Stopped");
    }
}
