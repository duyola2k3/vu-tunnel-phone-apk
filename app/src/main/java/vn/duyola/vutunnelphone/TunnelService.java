package vn.duyola.vutunnelphone;

import android.app.*;
import android.content.*;
import android.os.*;
import org.json.*;
import java.util.concurrent.atomic.AtomicReference;

/** Foreground service: SOCKS5 local + SSH tunnel + heartbeat/dang ky + nhan lenh xoay. */
public class TunnelService extends Service {
    public static final String ACTION_START = "vn.duyola.vutunnelphone.START";
    public static final String ACTION_STOP = "vn.duyola.vutunnelphone.STOP";
    public static final String ACTION_ROTATE = "vn.duyola.vutunnelphone.ROTATE";
    public static final String EXTRA_CONFIG = "config";

    public static final AtomicReference<String> STATUS = new AtomicReference<>("Chua chay");
    public static final AtomicReference<String> PROXY = new AtomicReference<>("");
    public static final AtomicReference<String> CURRENT_IP = new AtomicReference<>("");

    private Socks5Server socks;
    private SshTunnel tunnel;
    private Thread worker;
    private volatile boolean running;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_STICKY;
        String action = intent.getAction();
        if (ACTION_STOP.equals(action)) { stopAll(); stopSelf(); return START_NOT_STICKY; }
        if (ACTION_ROTATE.equals(action)) {
            new Thread(() -> {
                STATUS.set("Dang xoay IP...");
                String r = RotateHelper.rotate(this);
                STATUS.set(r);
            }).start();
            return START_STICKY;
        }
        if (ACTION_START.equals(action)) {
            String cfgJson = intent.getStringExtra(EXTRA_CONFIG);
            startForeground(1, notification("Vu Tunnel Phone dang chay"));
            startAll(cfgJson);
        }
        return START_STICKY;
    }

    private Notification notification(String text) {
        String ch = "vu-tunnel";
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(ch, "Vu Tunnel Phone", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(c);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, ch) : new Notification.Builder(this);
        return b.setContentTitle("Vu Tunnel Phone").setContentText(text)
                .setSmallIcon(android.R.drawable.ic_dialog_info).build();
    }

    private void startAll(String cfgJson) {
        if (running) return;
        running = true;
        worker = new Thread(() -> {
            try {
                JSONObject cfg = new JSONObject(cfgJson);
                String vpsHost = cfg.getString("vps_host");
                int sshPort = cfg.optInt("ssh_port", 22);
                String vpsUser = cfg.getString("vps_user");
                int webPort = cfg.optInt("web_port", 8080);
                String token = cfg.optString("api_token", "");
                String name = cfg.optString("name", "Phone");
                String socksPass = cfg.getString("socks_pass");
                String socksUser = cfg.optString("socks_user", "vu");
                int socksPort = cfg.optInt("socks_port", 1080);
                int rotateMin = cfg.optInt("rotate_min", 0);
                String phoneId = cfg.optString("phone_id", "");
                int remotePort = cfg.optInt("remote_port", 0);
                String base = "http://" + vpsHost + ":" + webPort;

                STATUS.set("Dang khoi dong SOCKS5...");
                socks = new Socks5Server(socksPort, socksUser, socksPass);
                socks.start();

                // Tu dang ky len server (neu server la Phone Manager + co token).
                // Neu dang ky duoc thi lay phone_id + cong tu server, khong can nhap tay.
                if (!token.isEmpty() && (phoneId.isEmpty() || remotePort == 0)) {
                    try {
                        STATUS.set("Dang dang ky len server...");
                        JSONObject reg = PhoneApi.register(base, token, name, socksPass, rotateMin);
                        phoneId = reg.getString("id");
                        remotePort = reg.getInt("remote_port");
                        MainActivity.saveRegistered(this, phoneId, remotePort);
                        STATUS.set("Da dang ky: " + phoneId + " cong " + remotePort);
                    } catch (Exception e) {
                        STATUS.set("Khong dang ky tu dong duoc (" + e.getMessage() + ") - dung che do thu cong");
                        if (phoneId.isEmpty() || remotePort == 0) {
                            STATUS.set("Chua co phone_id/cong: nhap tay tren man hinh chinh roi bam Chay lai");
                            running = false;
                            return;
                        }
                    }
                }
                if (phoneId.isEmpty() || remotePort == 0) {
                    STATUS.set("Chua co phone_id/cong");
                    running = false;
                    return;
                }
                PROXY.set(socksUser + ":" + socksPass + "@" + vpsHost + ":" + remotePort);

                STATUS.set("Dang noi SSH len " + vpsHost + "...");
                tunnel = new SshTunnel();
                tunnel.start(this, vpsHost, sshPort, vpsUser, remotePort, socksPort);
                STATUS.set("Dang chay - proxy: " + PROXY.get());

                long lastRotate = System.currentTimeMillis();
                while (running) {
                    // Tu noi lai tunnel neu rot
                    if (!tunnel.isRunning()) {
                        try { tunnel.start(this, vpsHost, sshPort, vpsUser, remotePort, socksPort); } catch (Exception ignored) {}
                    }
                    if (!socks.isRunning()) {
                        try { socks.start(); } catch (Exception ignored) {}
                    }
                    String ip = PhoneApi.myIp();
                    if (!ip.isEmpty()) CURRENT_IP.set(ip);
                    // Heartbeat + nhan job xoay (chi khi co token)
                    if (!token.isEmpty()) {
                        try {
                            JSONArray jobs = PhoneApi.heartbeat(base, token, phoneId, ip);
                            if (jobs != null) {
                                for (int i = 0; i < jobs.length(); i++) {
                                    JSONObject job = jobs.getJSONObject(i);
                                    if ("rotate".equals(job.optString("type"))) {
                                        STATUS.set("Nhan lenh xoay IP tu server...");
                                        String r = RotateHelper.rotate(this);
                                        String nip = PhoneApi.myIp();
                                        if (!nip.isEmpty()) CURRENT_IP.set(nip);
                                        PhoneApi.jobDone(base, token, phoneId, job.getLong("id"), r, nip);
                                        lastRotate = System.currentTimeMillis();
                                        STATUS.set(r + " - proxy: " + PROXY.get());
                                    }
                                }
                            }
                        } catch (Exception ignored) { /* mat mang tam thoi, vong sau thu lai */ }
                    }
                    // Hen gio xoay cuc bo (neu dat trong app)
                    if (rotateMin > 0 && System.currentTimeMillis() - lastRotate >= (long) rotateMin * 60 * 1000) {
                        String r = RotateHelper.rotate(this);
                        lastRotate = System.currentTimeMillis();
                        STATUS.set(r + " - proxy: " + PROXY.get());
                    }
                    Thread.sleep(15000);
                }
            } catch (Exception e) {
                STATUS.set("Loi: " + e.getMessage());
            }
        }, "tunnel-worker");
        worker.start();
    }

    private void stopAll() {
        running = false;
        try { if (tunnel != null) tunnel.stop(); } catch (Exception ignored) {}
        try { if (socks != null) socks.stop(); } catch (Exception ignored) {}
        STATUS.set("Da dung");
        PROXY.set("");
    }

    @Override
    public void onDestroy() { stopAll(); super.onDestroy(); }
}
