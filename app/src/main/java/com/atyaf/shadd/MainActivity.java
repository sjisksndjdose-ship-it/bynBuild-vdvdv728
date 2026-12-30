package com.atyaf.shadd;

import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity {

    private LocalStore store;
    private EditText etBridgeUrl, etPhone, etCode, et2fa, etTargets, etTemplate, etCount, etSleep;
    private Spinner spReason;
    private TextView tvStats, tvAccountsList, tvLog;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean runningReports = false;

    private static final String[] REASONS = {
            "سبام / إزعاج",
            "عنف",
            "محتوى إباحي",
            "إساءة للأطفال",
            "مواد مخدرة",
            "نشر معلومات شخصية",
            "انتحال / احتيال",
            "حقوق نشر",
            "أخرى"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        store = new LocalStore(this);
        bindViews();
        loadSavedToUi();
        bindEvents();
    }

    private void bindViews() {
        etBridgeUrl = findViewById(R.id.etBridgeUrl);
        etPhone = findViewById(R.id.etPhone);
        etCode = findViewById(R.id.etCode);
        et2fa = findViewById(R.id.et2fa);
        etTargets = findViewById(R.id.etTargets);
        etTemplate = findViewById(R.id.etTemplate);
        etCount = findViewById(R.id.etCount);
        etSleep = findViewById(R.id.etSleep);
        spReason = findViewById(R.id.spReason);
        tvStats = findViewById(R.id.tvStats);
        tvAccountsList = findViewById(R.id.tvAccountsList);
        tvLog = findViewById(R.id.tvLog);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, REASONS);
        spReason.setAdapter(adapter);
    }

    private void loadSavedToUi() {
        etBridgeUrl.setText(store.getBridgeUrl());
        etTargets.setText(store.getTargets());
        etTemplate.setText(store.getTemplate());
        etCount.setText(String.valueOf(store.getCount()));
        etSleep.setText(String.valueOf(store.getSleepSec()));

        String savedReason = store.getReason();
        for (int i = 0; i < REASONS.length; i++) {
            if (REASONS[i].equals(savedReason)) {
                spReason.setSelection(i);
                break;
            }
        }
        refreshStatsAndAccounts();
    }

    private void refreshStatsAndAccounts() {
        List<JSONObject> accs = store.getAccounts();
        tvStats.setText("الحسابات: " + accs.size() + " | البلاغات: " + store.getTotalReports());
        if (accs.isEmpty()) {
            tvAccountsList.setText("لا توجد حسابات محفوظة.");
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < accs.size(); i++) {
                JSONObject o = accs.get(i);
                sb.append(i + 1).append(". ").append(o.optString("phone", "حساب"))
                        .append(" (").append(o.optString("label", "جلسة")).append(")\n");
            }
            tvAccountsList.setText(sb.toString().trim());
        }
    }

    private void appendLog(String line) {
        mainHandler.post(() -> {
            String cur = tvLog.getText().toString();
            String next = cur + "\n" + line;
            if (next.length() > 6000) {
                next = next.substring(next.length() - 6000);
            }
            tvLog.setText(next);
        });
    }

    private String getBridgeUrlOrWarn() {
        String url = etBridgeUrl.getText().toString().trim();
        if (url.isEmpty()) url = store.getBridgeUrl();
        if (url.isEmpty()) {
            appendLog("[خطأ] أدخل رابط خادم Telethon أولاً في الإعدادات.");
            return null;
        }
        store.saveBridgeUrl(url);
        return url;
    }

    private void bindEvents() {
        findViewById(R.id.btnSaveBridge).setOnClickListener(v -> {
            String url = etBridgeUrl.getText().toString().trim();
            store.saveBridgeUrl(url);
            appendLog("[إعدادات] تم حفظ رابط خادم Telethon.");
        });

        findViewById(R.id.btnSendCode).setOnClickListener(v -> {
            String phone = etPhone.getText().toString().trim();
            if (phone.length() < 7) {
                appendLog("[خطأ] أدخل رقم هاتف صحيح.");
                return;
            }
            String bridge = getBridgeUrlOrWarn();
            if (bridge == null) return;
            appendLog("[دخول] جاري طلب الكود لـ " + phone + "...");
            TelegramBridge.sendCode(bridge, store.getApiId(), store.getApiHash(), phone, (ok, msg, data) ->
                    appendLog((ok ? "[نجاح] " : "[فشل] ") + msg));
        });

        findViewById(R.id.btnAddSession).setOnClickListener(v -> {
            final EditText input = new EditText(this);
            input.setHint("الصق StringSession هنا");
            new AlertDialog.Builder(this)
                    .setTitle("إضافة جلسة Telethon")
                    .setView(input)
                    .setPositiveButton("حفظ", (d, w) -> {
                        String sess = input.getText().toString().trim();
                        if (sess.length() < 16) {
                            appendLog("[خطأ] جلسة غير صالحة.");
                            return;
                        }
                        String phone = etPhone.getText().toString().trim();
                        if (phone.isEmpty()) phone = "حساب_جلسة";
                        store.addAccount(phone, sess, "StringSession");
                        refreshStatsAndAccounts();
                        appendLog("[حساب] تم حفظ الحساب محلياً: " + phone);
                    })
                    .setNegativeButton("إلغاء", null)
                    .show();
        });

        findViewById(R.id.btnVerifyLogin).setOnClickListener(v -> {
            String phone = etPhone.getText().toString().trim();
            String code = etCode.getText().toString().trim();
            String p2fa = et2fa.getText().toString().trim();
            if (phone.isEmpty() || code.isEmpty()) {
                appendLog("[خطأ] أدخل رقم الهاتف وكود التحقق.");
                return;
            }
            String bridge = getBridgeUrlOrWarn();
            if (bridge == null) return;
            appendLog("[دخول] جاري التحقق من الحساب " + phone + "...");
            TelegramBridge.verifyLogin(bridge, store.getApiId(), store.getApiHash(), phone, code, p2fa, (ok, msg, data) -> {
                if (ok) {
                    String session = data != null ? data.optString("session", "VERIFIED") : "VERIFIED";
                    mainHandler.post(() -> {
                        store.addAccount(phone, session, "Telethon");
                        refreshStatsAndAccounts();
                    });
                    appendLog("[نجاح] تم حفظ الحساب الحقيقي: " + phone);
                } else {
                    appendLog("[فشل] " + msg);
                }
            });
        });

        findViewById(R.id.btnClearAccounts).setOnClickListener(v -> {
            store.clearAccounts();
            refreshStatsAndAccounts();
            appendLog("[حسابات] تم مسح جميع الحسابات المحفوظة.");
        });

        findViewById(R.id.btnStartReport).setOnClickListener(v -> {
            if (runningReports) {
                appendLog("[تنبيه] الإرسال يعمل بالفعل.");
                return;
            }
            String bridge = getBridgeUrlOrWarn();
            if (bridge == null) return;

            String targets = etTargets.getText().toString().trim();
            String template = etTemplate.getText().toString().trim();
            int count = Math.max(1, parseIntSafe(etCount.getText().toString(), 1));
            double sleepSec = parseDoubleSafe(etSleep.getText().toString(), 5.0);
            String reason = (String) spReason.getSelectedItem();

            store.saveReportSettings(targets, template, count, sleepSec, reason);

            List<JSONObject> accs = store.getAccounts();
            if (accs.isEmpty()) {
                appendLog("[خطأ] أضف حساباً واحداً على الأقل من قسم الإعدادات.");
                return;
            }
            if (targets.isEmpty()) {
                appendLog("[خطأ] أضف رابط هدف واحد على الأقل.");
                return;
            }

            runningReports = true;
            appendLog("[بدء] إرسال حقيقي عبر الخادم (" + count + ") | السبب: " + reason);

            new Thread(() -> {
                String[] lines = targets.split("\r?\n");
                int sentOk = 0;
                for (int round = 0; round < count && runningReports; round++) {
                    for (String link : lines) {
                        if (!runningReports) break;
                        String target = link.trim();
                        if (target.isEmpty()) continue;

                        CountDownLatch latch = new CountDownLatch(1);
                        final boolean[] success = {false};
                        final String[] msgOut = {""};

                        TelegramBridge.sendReport(bridge, store.getApiId(), store.getApiHash(), accs, target, reason, template, (ok, msg, data) -> {
                            success[0] = ok;
                            msgOut[0] = msg;
                            latch.countDown();
                        });

                        try {
                            latch.await(35, TimeUnit.SECONDS);
                        } catch (InterruptedException ignored) {
                            break;
                        }

                        if (success[0]) {
                            sentOk++;
                            mainHandler.post(() -> {
                                store.addTotalReports(1);
                                refreshStatsAndAccounts();
                            });
                            appendLog("[بلاغ #" + sentOk + "] ناجح | الهدف: " + target + " | " + msgOut[0]);
                        } else {
                            appendLog("[بلاغ فاشل] الهدف: " + target + " | " + msgOut[0]);
                        }

                        try {
                            Thread.sleep((long) (Math.max(1.0, sleepSec) * 1000L));
                        } catch (InterruptedException ignored) {
                            break;
                        }
                    }
                }
                runningReports = false;
                appendLog("[انتهى] تم إرسال " + sentOk + " بلاغ ناجح.");
            }).start();
        });

        findViewById(R.id.btnStopReport).setOnClickListener(v -> {
            runningReports = false;
            appendLog("[إيقاف] تم إيقاف عملية الإرسال.");
        });

        findViewById(R.id.btnJoinPrivate).setOnClickListener(v -> {
            String bridge = getBridgeUrlOrWarn();
            if (bridge == null) return;
            String targets = etTargets.getText().toString().trim();
            if (targets.isEmpty()) {
                appendLog("[خطأ] أدخل رابط الدعوة أو القناة أولاً.");
                return;
            }
            List<JSONObject> accs = store.getAccounts();
            if (accs.isEmpty()) {
                appendLog("[خطأ] لا توجد حسابات محفوظة.");
                return;
            }
            String firstTarget = targets.split("\r?\n")[0].trim();
            appendLog("[انضمام] جاري الانضمام إلى: " + firstTarget);
            TelegramBridge.joinPrivate(bridge, store.getApiId(), store.getApiHash(), accs, firstTarget, (ok, msg, data) ->
                    appendLog((ok ? "[نجاح] " : "[فشل] ") + msg));
        });
    }

    private int parseIntSafe(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private double parseDoubleSafe(String s, double def) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return def;
        }
    }
}
