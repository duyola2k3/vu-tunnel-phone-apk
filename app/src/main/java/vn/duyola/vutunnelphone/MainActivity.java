package vn.duyola.vutunnelphone;

import android.app.Activity;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

/** Man hinh chinh: dien VPS 1 lan, bam Chay la phone tu dang ky + hien len server, xuat proxy ra.
 *  Chi can them key SSH len VPS 1 lan duy nhat (nut Sao chep key). */
public class MainActivity extends Activity {
    private static final String PREF = "vu-tunnel-phone";
    private EditText etHost, etSshPort, etUser, etWebPort, etToken, etName, etSocksUser, etSocksPass, etPhoneId, etRemotePort, etRotate;
    private TextView tvStatus, tvProxy, tvIp, tvKey;
    private Handler handler = new Handler();
    private SharedPreferences pref;

    public static void saveRegistered(Context ctx, String phoneId, int remotePort) {
        SharedPreferences p = ctx.getSharedPreferences(PREF, MODE_PRIVATE);
        p.edit().putString("phone_id", phoneId).putInt("remote_port", remotePort).apply();
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pref = getSharedPreferences(PREF, MODE_PRIVATE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 24, 24, 24);
        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);

        TextView title = new TextView(this);
        title.setText("Vu Tunnel Phone v1.0");
        title.setTextSize(22);
        root.addView(title);
        TextView sub = new TextView(this);
        sub.setText("Chi can chay app la phone tu dang ky + hien len server, proxy xuat ra o duoi.");
        root.addView(sub);

        etHost = addField(root, "IP VPS", "vps_host", "");
        etSshPort = addField(root, "Cong SSH (mac dinh 22)", "ssh_port", "22");
        etUser = addField(root, "User SSH tren VPS", "vps_user", "tunnel");
        etWebPort = addField(root, "Cong web server (Phone Manager 8080, Tunnel Server thi de trong)", "web_port", "8080");
        etToken = addField(root, "API token (chi ban Phone Manager, de trong neu dung Tunnel Server)", "api_token", "");
        etName = addField(root, "Ten phone", "name", "phone01");
        etSocksUser = addField(root, "User SOCKS5", "socks_user", "vu");
        etSocksPass = addField(root, "Mat khau SOCKS5 (chi chu + so)", "socks_pass", "");
        etPhoneId = addField(root, "Phone ID (tu dien neu dang ky duoc, khong thi nhap tay)", "phone_id", "");
        etRemotePort = addField(root, "Cong proxy tren VPS (11080-11089, tu dien neu dang ky duoc)", "remote_port", "11080");
        etRotate = addField(root, "Xoay IP sau moi N phut (0 = khong tu xoay)", "rotate_min", "0");

        Button btnKey = new Button(this);
        btnKey.setText("Sao chep SSH key (them len VPS 1 lan duy nhat)");
        btnKey.setOnClickListener(v -> {
            try {
                String pub = KeyManager.getOrCreatePublicKey(this);
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("ssh-key", pub));
                tvKey.setText(pub);
                toast("Da sao chep key - chay: bash server/them-phone.sh <ten> <so> roi dan key vao");
            } catch (Exception e) { toast("Khong tao duoc key: " + e.getMessage()); }
        });
        root.addView(btnKey);
        tvKey = new TextView(this);
        tvKey.setTextIsSelectable(true);
        root.addView(tvKey);

        Button btnStart = new Button(this);
        btnStart.setText("CHAY - tu dang ky + len server");
        btnStart.setOnClickListener(v -> {
            saveAll();
            try {
                JSONObject cfg = readConfig();
                Intent i = new Intent(this, TunnelService.class);
                i.setAction(TunnelService.ACTION_START);
                i.putExtra(TunnelService.EXTRA_CONFIG, cfg.toString());
                startService(i);
                toast("Dang chay...");
            } catch (Exception e) { toast("Loi: " + e.getMessage()); }
        });
        root.addView(btnStart);

        Button btnStop = new Button(this);
        btnStop.setText("DUNG");
        btnStop.setOnClickListener(v -> {
            Intent i = new Intent(this, TunnelService.class);
            i.setAction(TunnelService.ACTION_STOP);
            startService(i);
        });
        root.addView(btnStop);

        Button btnRotate = new Button(this);
        btnRotate.setText("XOAY IP NGAY");
        btnRotate.setOnClickListener(v -> {
            Intent i = new Intent(this, TunnelService.class);
            i.setAction(TunnelService.ACTION_ROTATE);
            startService(i);
        });
        root.addView(btnRotate);

        Button btnCopy = new Button(this);
        btnCopy.setText("Sao chep proxy (user:pass@VPS:cong)");
        btnCopy.setOnClickListener(v -> {
            String p = TunnelService.PROXY.get();
            if (p == null || p.isEmpty()) { toast("Chua co proxy - bam CHAY truoc"); return; }
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("proxy", p));
            toast("Da sao chep: " + p);
        });
        root.addView(btnCopy);

        tvStatus = new TextView(this); tvStatus.setTextIsSelectable(true); root.addView(tvStatus);
        tvProxy = new TextView(this); tvProxy.setTextIsSelectable(true); root.addView(tvProxy);
        tvIp = new TextView(this); tvIp.setTextIsSelectable(true); root.addView(tvIp);

        handler.post(new Runnable() {
            @Override public void run() {
                tvStatus.setText("Trang thai: " + TunnelService.STATUS.get());
                tvProxy.setText("Proxy: " + TunnelService.PROXY.get());
                tvIp.setText("IP hien tai: " + TunnelService.CURRENT_IP.get());
                // Cap nhat phone_id/cong neu service vua dang ky xong
                String pid = pref.getString("phone_id", "");
                if (!pid.isEmpty() && !pid.equals(etPhoneId.getText().toString())) {
                    etPhoneId.setText(pid);
                    etRemotePort.setText(String.valueOf(pref.getInt("remote_port", 11080)));
                }
                handler.postDelayed(this, 2000);
            }
        });
    }

    private EditText addField(LinearLayout root, String label, String key, String def) {
        TextView tv = new TextView(this); tv.setText(label); root.addView(tv);
        EditText et = new EditText(this);
        et.setText(pref.getString(key, def));
        root.addView(et);
        return et;
    }

    private void saveAll() {
        pref.edit()
            .putString("vps_host", etHost.getText().toString().trim())
            .putString("ssh_port", etSshPort.getText().toString().trim())
            .putString("vps_user", etUser.getText().toString().trim())
            .putString("web_port", etWebPort.getText().toString().trim())
            .putString("api_token", etToken.getText().toString().trim())
            .putString("name", etName.getText().toString().trim())
            .putString("socks_user", etSocksUser.getText().toString().trim())
            .putString("socks_pass", etSocksPass.getText().toString().trim())
            .putString("phone_id", etPhoneId.getText().toString().trim())
            .putString("remote_port", etRemotePort.getText().toString().trim())
            .putString("rotate_min", etRotate.getText().toString().trim())
            .apply();
    }

    private JSONObject readConfig() throws Exception {
        JSONObject c = new JSONObject();
        String host = etHost.getText().toString().trim();
        if (host.isEmpty()) throw new Exception("Chua nhap IP VPS");
        String pass = etSocksPass.getText().toString().trim();
        if (pass.isEmpty()) throw new Exception("Chua nhap mat khau SOCKS5");
        c.put("vps_host", host);
        c.put("ssh_port", parseInt(etSshPort.getText().toString(), 22));
        c.put("vps_user", etUser.getText().toString().trim());
        c.put("web_port", parseInt(etWebPort.getText().toString(), 8080));
        c.put("api_token", etToken.getText().toString().trim());
        c.put("name", etName.getText().toString().trim());
        c.put("socks_user", etSocksUser.getText().toString().trim());
        c.put("socks_pass", pass);
        c.put("phone_id", etPhoneId.getText().toString().trim());
        c.put("remote_port", parseInt(etRemotePort.getText().toString(), 0));
        c.put("rotate_min", parseInt(etRotate.getText().toString(), 0));
        return c;
    }

    private int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override
    protected void onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy(); }
}
