package vn.duyola.vutunnelphone;

import android.content.*;
import android.provider.Settings;
import java.io.*;

/** Xoay IP: bat che do may bay 8 giay roi tat.
 *  Can quyen WRITE_SECURE_SETTINGS (cap 1 lan qua ADB) hoac root.
 *  Tra ve chuoi ket qua de hien len man hinh / bao ve server. */
public class RotateHelper {
    public static String rotate(Context ctx) {
        String oldIp = PhoneApi.myIp();
        boolean ok = setAirplane(ctx, true);
        if (!ok) {
            // Thu root
            ok = runSu("settings put global airplane_mode_on 1; am broadcast -a android.intent.action.AIRPLANE_MODE --ez state true");
        }
        if (!ok) return "FAIL: khong bat duoc che do may bay - can cap quyen ADB (xem HUONG-DAN) hoac root";
        try { Thread.sleep(8000); } catch (InterruptedException ignored) {}
        setAirplane(ctx, false);
        runSu("settings put global airplane_mode_on 0; am broadcast -a android.intent.action.AIRPLANE_MODE --ez state false");
        // Doi mang ve toi da 30 giay
        String newIp = "";
        for (int i = 0; i < 30; i++) {
            try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
            newIp = PhoneApi.myIp();
            if (newIp != null && !newIp.isEmpty()) break;
        }
        if (newIp == null) newIp = "";
        if (!newIp.isEmpty() && !newIp.equals(oldIp)) {
            return "OK: IP doi " + oldIp + " -> " + newIp;
        }
        return "CHUA DOI: IP van " + (newIp.isEmpty() ? "?" : newIp) + " (nha mang cap lai IP cu)";
    }

    private static boolean setAirplane(Context ctx, boolean on) {
        try {
            Settings.Global.putInt(ctx.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, on ? 1 : 0);
            Intent i = new Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED);
            i.putExtra("state", on);
            ctx.sendBroadcast(i);
            return true;
        } catch (Exception e) { return false; }
    }

    private static boolean runSu(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            p.waitFor();
            return p.exitValue() == 0;
        } catch (Exception e) { return false; }
    }
}
