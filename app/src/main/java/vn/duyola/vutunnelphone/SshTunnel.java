package vn.duyola.vutunnelphone;

import android.content.Context;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import java.util.Properties;

/** SSH reverse tunnel bang JSch (thuan Java, khong can binary goc - tranh loi ET_EXEC). */
public class SshTunnel {
    private Session session;
    private volatile boolean running;

    public synchronized void start(Context ctx, String host, int sshPort, String user,
                                   int remotePort, int localPort) throws Exception {
        stop();
        JSch jsch = new JSch();
        jsch.addIdentity(KeyManager.getPrivatePath(ctx));
        session = jsch.getSession(user, host, sshPort);
        Properties cfg = new Properties();
        cfg.put("StrictHostKeyChecking", "no");
        // May chu cu chi ho tro ssh-rsa: bat lai thuat toan chu ky cu neu can.
        cfg.put("server_host_key", "ssh-rsa,ssh-ed25519,ecdsa-sha2-nistp256");
        session.setConfig(cfg);
        session.setTimeout(15000);
        session.connect(15000);
        // "*" = nghe 0.0.0.0 tren VPS, can GatewayPorts yes tren server.
        session.setPortForwardingR("*", remotePort, "127.0.0.1", localPort);
        running = true;
    }

    public synchronized void stop() {
        running = false;
        try { if (session != null) session.disconnect(); } catch (Exception ignored) {}
        session = null;
    }

    public boolean isRunning() {
        return running && session != null && session.isConnected();
    }
}
