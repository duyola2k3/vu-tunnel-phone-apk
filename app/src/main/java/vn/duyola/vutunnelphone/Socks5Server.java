package vn.duyola.vutunnelphone;

import java.io.*;
import java.net.*;

/** SOCKS5 server don gian, chi TCP CONNECT, co user/pass. Giong socks5.py. */
public class Socks5Server {
    private final int port;
    private final String user, pass;
    private ServerSocket server;
    private volatile boolean running;
    private Thread acceptThread;

    public Socks5Server(int port, String user, String pass) {
        this.port = port; this.user = user; this.pass = pass;
    }

    public synchronized void start() throws IOException {
        if (running) return;
        server = new ServerSocket();
        server.setReuseAddress(true);
        server.bind(new InetSocketAddress("127.0.0.1", port));
        running = true;
        acceptThread = new Thread(() -> {
            while (running) {
                try {
                    Socket c = server.accept();
                    new Thread(() -> handle(c)).start();
                } catch (IOException e) { if (running) { /* log */ } }
            }
        }, "socks5-accept");
        acceptThread.start();
    }

    public synchronized void stop() {
        running = false;
        try { if (server != null) server.close(); } catch (IOException ignored) {}
    }

    public boolean isRunning() { return running; }

    private static byte[] readExact(InputStream in, int n) throws IOException {
        byte[] b = new byte[n]; int off = 0;
        while (off < n) {
            int r = in.read(b, off, n - off);
            if (r < 0) throw new IOException("dong ket noi");
            off += r;
        }
        return b;
    }

    private void handle(Socket client) {
        Socket remote = null;
        try {
            client.setSoTimeout(30000);
            InputStream in = client.getInputStream();
            OutputStream out = client.getOutputStream();
            byte[] h = readExact(in, 2);
            if (h[0] != 5) return;
            byte[] methods = readExact(in, h[1] & 0xFF);
            boolean hasAuth = false;
            for (byte m : methods) if (m == 0x02) hasAuth = true;
            if (user != null && !user.isEmpty() && hasAuth) {
                out.write(new byte[]{0x05, 0x02}); out.flush();
                readExact(in, 1);
                int ulen = readExact(in, 1)[0] & 0xFF;
                String uname = new String(readExact(in, ulen), "UTF-8");
                int plen = readExact(in, 1)[0] & 0xFF;
                String passwd = new String(readExact(in, plen), "UTF-8");
                if (uname.equals(user) && passwd.equals(pass)) {
                    out.write(new byte[]{0x01, 0x00});
                } else {
                    out.write(new byte[]{0x01, 0x01}); out.flush(); return;
                }
                out.flush();
            } else if (user == null || user.isEmpty()) {
                out.write(new byte[]{0x05, 0x00}); out.flush();
            } else {
                out.write(new byte[]{0x05, (byte) 0xFF}); out.flush(); return;
            }
            byte[] req = readExact(in, 4);
            if (req[0] != 5 || req[1] != 1) {
                out.write(new byte[]{0x05, 0x07, 0, 1, 0, 0, 0, 0, 0, 0}); out.flush(); return;
            }
            String host; int atyp = req[3] & 0xFF;
            if (atyp == 1) {
                byte[] a = readExact(in, 4);
                host = (a[0] & 0xFF) + "." + (a[1] & 0xFF) + "." + (a[2] & 0xFF) + "." + (a[3] & 0xFF);
            } else if (atyp == 3) {
                int ln = readExact(in, 1)[0] & 0xFF;
                host = new String(readExact(in, ln), "UTF-8");
            } else {
                out.write(new byte[]{0x05, 0x08, 0, 1, 0, 0, 0, 0, 0, 0}); out.flush(); return;
            }
            byte[] pb = readExact(in, 2);
            int dport = ((pb[0] & 0xFF) << 8) | (pb[1] & 0xFF);
            remote = new Socket();
            remote.connect(new InetSocketAddress(host, dport), 15000);
            remote.setSoTimeout(0);
            out.write(new byte[]{0x05, 0x00, 0, 1, 0, 0, 0, 0, 0, 0}); out.flush();
            relay(client, remote);
        } catch (Exception ignored) {
        } finally {
            try { client.close(); } catch (IOException ignored) {}
            try { if (remote != null) remote.close(); } catch (IOException ignored) {}
        }
    }

    private void relay(Socket a, Socket b) {
        Thread t1 = new Thread(() -> pump(a, b));
        Thread t2 = new Thread(() -> pump(b, a));
        t1.start(); t2.start();
        try { t1.join(); t2.join(); } catch (InterruptedException ignored) {}
    }

    private void pump(Socket from, Socket to) {
        try {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) >= 0) {
                out.write(buf, 0, n); out.flush();
            }
        } catch (IOException ignored) {
        } finally {
            try { from.shutdownInput(); } catch (Exception ignored) {}
            try { to.shutdownOutput(); } catch (Exception ignored) {}
        }
    }
}
