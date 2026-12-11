package vn.duyola.vutunnelphone;

import android.content.Context;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.KeyPair;
import java.io.*;

/** Sinh khoa RSA 2048 cho SSH, luu private trong bo nho rieng cua app, tra public key dang OpenSSH. */
public class KeyManager {
    private static final String PRIV = "id_rsa";
    private static final String PUB = "id_rsa.pub";

    public static synchronized String getOrCreatePublicKey(Context ctx) throws Exception {
        File pubFile = new File(ctx.getFilesDir(), PUB);
        File privFile = new File(ctx.getFilesDir(), PRIV);
        if (pubFile.exists() && privFile.exists()) {
            return read(pubFile);
        }
        JSch jsch = new JSch();
        KeyPair kp = KeyPair.genKeyPair(jsch, KeyPair.RSA, 2048);
        kp.writePrivateKey(privFile.getAbsolutePath());
        kp.writePublicKey(pubFile.getAbsolutePath(), "vu-tunnel-phone");
        kp.dispose();
        return read(pubFile);
    }

    public static String getPrivatePath(Context ctx) {
        return new File(ctx.getFilesDir(), PRIV).getAbsolutePath();
    }

    public static boolean hasKey(Context ctx) {
        return new File(ctx.getFilesDir(), PRIV).exists();
    }

    private static String read(File f) throws IOException {
        StringBuilder sb = new StringBuilder();
        BufferedReader br = new BufferedReader(new FileReader(f));
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close();
        return sb.toString().trim();
    }
}
