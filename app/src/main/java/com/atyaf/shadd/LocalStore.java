package com.atyaf.shadd;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class LocalStore {
    private static final String PREFS = "atyaf_local_store_v3";
    private static final int FIXED_API_ID = 2040;
    private static final String FIXED_API_HASH = "b18441a1ff607e10a989891a5462e627";

    private final SharedPreferences prefs;

    public LocalStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public int getApiId() {
        return FIXED_API_ID;
    }

    public String getApiHash() {
        return FIXED_API_HASH;
    }

    public void saveBridgeUrl(String url) {
        prefs.edit().putString("bridge_url", url == null ? "" : url.trim()).apply();
    }

    public String getBridgeUrl() {
        return prefs.getString("bridge_url", "");
    }

    public void saveReportSettings(String targets, String template, int count, double sleepSec, String reason) {
        prefs.edit()
                .putString("targets", targets)
                .putString("template", template)
                .putInt("count", count)
                .putString("sleep_sec", String.valueOf(sleepSec))
                .putString("reason", reason)
                .apply();
    }

    public String getTargets() {
        return prefs.getString("targets", "");
    }

    public String getTemplate() {
        return prefs.getString("template", "مخالفة لشروط استخدام تيليجرام");
    }

    public int getCount() {
        return prefs.getInt("count", 1);
    }

    public double getSleepSec() {
        try {
            return Double.parseDouble(prefs.getString("sleep_sec", "5.0"));
        } catch (Exception e) {
            return 5.0;
        }
    }

    public String getReason() {
        return prefs.getString("reason", "سبام / إزعاج");
    }

    public int getTotalReports() {
        return prefs.getInt("total_reports", 0);
    }

    public void addTotalReports(int delta) {
        prefs.edit().putInt("total_reports", Math.max(0, getTotalReports() + delta)).apply();
    }

    public List<JSONObject> getAccounts() {
        List<JSONObject> list = new ArrayList<>();
        String raw = prefs.getString("accounts_json", "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) list.add(o);
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public void addAccount(String phone, String sessionString, String label) {
        List<JSONObject> list = getAccounts();
        JSONArray arr = new JSONArray();
        for (JSONObject o : list) {
            arr.put(o);
        }
        try {
            JSONObject item = new JSONObject();
            item.put("phone", phone);
            item.put("session", sessionString);
            item.put("label", label);
            item.put("added_at", System.currentTimeMillis());
            arr.put(item);
            prefs.edit().putString("accounts_json", arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public void clearAccounts() {
        prefs.edit().putString("accounts_json", "[]").apply();
    }
}
