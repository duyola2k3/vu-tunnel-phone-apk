package vn.duyola.vutunnelphone;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** Goi API Vu Proxy Phone Manager tren VPS (web 8080). Neu VPS la ban Tunnel Server
 *  (khong co web/API) thi cac ham nay tra loi va app chuyen sang che do thu cong. */
public class PhoneApi {
    public static class Result {
        public boolean ok; public String json; public String error;
    }

    private static Result call(String base, String path, String method, String token, String body) {
        Result r = new Result();
        HttpURLConnection c = null;
        try {
            URL url = new URL(base + path);
            c = (HttpURLConnection) url.openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            c.setRequestProperty("X-Api-Token", token);
            c.setRequestProperty("Content-Type", "application/json");
            if (body != null) {
                c.setDoOutput(true);
                OutputStream os = c.getOutputStream();
                os.write(body.getBytes(StandardCharsets.UTF_8));
                os.close();
            }
            int code = c.getResponseCode();
            InputStream is = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            StringBuilder sb = new StringBuilder();
            if (is != null) {
                BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
                String line; while ((line = br.readLine()) != null) sb.append(line);
            }
            r.json = sb.toString();
            r.ok = code >= 200 && code < 300;
            if (!r.ok) r.error = "HTTP " + code + ": " + r.json;
            return r;
        } catch (Exception e) {
            r.ok = false; r.error = e.getMessage();
            return r;
        } finally { if (c != null) c.disconnect(); }
    }

    /** Tu dang ky phone moi, tra ve id + cong. */
    public static JSONObject register(String base, String token, String name, String socksPass, int rotateMin) throws Exception {
        JSONObject b = new JSONObject();
        b.put("name", name);
        b.put("socks_pass", socksPass);
        b.put("rotate_minutes", rotateMin);
        Result r = call(base, "/api/phones", "POST", token, b.toString());
        if (!r.ok) throw new Exception(r.error != null ? r.error : "Dang ky that bai");
        return new JSONObject(r.json);
    }

    /** Heartbeat, tra ve danh sach job dang cho (vd rotate). */
    public static JSONArray heartbeat(String base, String token, String phoneId, String ip) throws Exception {
        JSONObject b = new JSONObject();
        b.put("ip", ip);
        Result r = call(base, "/api/phones/" + phoneId + "/heartbeat", "POST", token, b.toString());
        if (!r.ok) throw new Exception(r.error != null ? r.error : "Heartbeat that bai");
        return new JSONObject(r.json).optJSONArray("jobs");
    }

    public static void jobDone(String base, String token, String phoneId, long jobId, String result, String newIp) throws Exception {
        JSONObject b = new JSONObject();
        b.put("result", result);
        b.put("new_ip", newIp);
        Result r = call(base, "/api/phones/" + phoneId + "/jobs/" + jobId + "/done", "POST", token, b.toString());
        if (!r.ok) throw new Exception(r.error != null ? r.error : "Bao done that bai");
    }

    public static void rotateNow(String base, String token, String phoneId) throws Exception {
        Result r = call(base, "/api/phones/" + phoneId + "/rotate", "POST", token, "{}");
        if (!r.ok) throw new Exception(r.error != null ? r.error : "Xep lenh xoay that bai");
    }

    public static String myIp() {
        HttpURLConnection c = null;
        try {
            URL url = new URL("https://api.ipify.org");
            c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
            String ip = br.readLine();
            return ip != null ? ip.trim() : "";
        } catch (Exception e) { return ""; }
        finally { if (c != null) c.disconnect(); }
    }
}
