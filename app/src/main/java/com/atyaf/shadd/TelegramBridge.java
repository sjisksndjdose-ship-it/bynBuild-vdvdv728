package com.atyaf.shadd;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class TelegramBridge {

    public interface Callback {
        void onResult(boolean ok, String message, JSONObject data);
    }

    public static void sendCode(String bridgeUrl, int apiId, String apiHash, String phone, Callback cb) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("api_id", apiId);
            payload.put("api_hash", apiHash);
            payload.put("phone", phone);
        } catch (Exception ignored) {
        }
        postJson(normalizeUrl(bridgeUrl, "/auth/send_code"), payload, cb);
    }

    public static void verifyLogin(String bridgeUrl, int apiId, String apiHash, String phone, String code, String password2fa, Callback cb) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("api_id", apiId);
            payload.put("api_hash", apiHash);
            payload.put("phone", phone);
            payload.put("code", code);
            payload.put("password_2fa", password2fa);
        } catch (Exception ignored) {
        }
        postJson(normalizeUrl(bridgeUrl, "/auth/verify"), payload, cb);
    }

    public static void sendReport(String bridgeUrl, int apiId, String apiHash, List<JSONObject> accounts,
                                  String target, String reason, String template, Callback cb) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("api_id", apiId);
            payload.put("api_hash", apiHash);
            payload.put("target", target);
            payload.put("reason", reason);
            payload.put("template", template);
            JSONArray accArr = new JSONArray();
            for (JSONObject a : accounts) accArr.put(a);
            payload.put("accounts", accArr);
        } catch (Exception ignored) {
        }
        postJson(normalizeUrl(bridgeUrl, "/report/send"), payload, cb);
    }

    public static void joinPrivate(String bridgeUrl, int apiId, String apiHash, List<JSONObject> accounts,
                                   String target, Callback cb) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("api_id", apiId);
            payload.put("api_hash", apiHash);
            payload.put("target", target);
            JSONArray accArr = new JSONArray();
            for (JSONObject a : accounts) accArr.put(a);
            payload.put("accounts", accArr);
        } catch (Exception ignored) {
        }
        postJson(normalizeUrl(bridgeUrl, "/chat/join"), payload, cb);
    }

    private static String normalizeUrl(String base, String path) {
        String b = base == null ? "" : base.trim();
        if (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        return b + path;
    }

    public static void postJson(String endpointUrl, JSONObject payload, Callback cb) {
        new Thread(() -> {
            try {
                URL url = new URL(endpointUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setDoOutput(true);
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(30000);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                }
                int code = conn.getResponseCode();
                BufferedReader br = new BufferedReader(new InputStreamReader(
                        code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream(),
                        StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                JSONObject json = new JSONObject(sb.toString());
                boolean ok = json.optBoolean("ok", code >= 200 && code < 300);
                cb.onResult(ok, json.optString("message", json.toString()), json);
            } catch (Exception e) {
                cb.onResult(false, e.getMessage(), null);
            }
        }).start();
    }
}
