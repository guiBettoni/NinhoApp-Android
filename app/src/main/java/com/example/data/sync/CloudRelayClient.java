package com.example.data.sync;

import android.util.Base64;

import com.example.model.BabyCareConstants;
import com.example.model.JsonCodec;
import com.example.model.RelayEnvelope;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class CloudRelayClient {
    public interface SseListener {
        void onOpen();
        void onMessage(String rawMessage);
        void onError();
    }

    public interface CloseableHandle {
        void close();
    }

    private static final MediaType MEDIA_TEXT_PLAIN = MediaType.get("text/plain; charset=utf-8");

    private final OkHttpClient shortClient = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build();

    private final OkHttpClient sseClient = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS)
            .build();

    private final SecureRandom secureRandom = new SecureRandom();

    public String deriveFamilyTopic(String familyCode) {
        try {
            String normalized = familyCode.trim().toLowerCase(Locale.ROOT);
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(("ninho_v2_topic:" + normalized).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format(Locale.US, "%02x", b & 0xff));
            }
            return "ninho-bebe-" + hex.substring(0, 24);
        } catch (Exception e) {
            return "ninho-bebe-" + familyCode.trim().toLowerCase(Locale.US);
        }
    }

    private SecretKeySpec deriveAesKey(String familyCode) throws Exception {
        String normalized = familyCode.trim().toLowerCase(Locale.US);
        byte[] rawKey = MessageDigest.getInstance("SHA-256")
                .digest(("ninho_v2_aes:" + normalized).getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(rawKey, "AES");
    }

    public String encryptEnvelope(String familyCode, RelayEnvelope envelope) throws Exception {
        SecretKeySpec key = deriveAesKey(familyCode);
        byte[] iv = new byte[12];
        secureRandom.nextBytes(iv);
        byte[] plainBytes = JsonCodec.relayEnvelopeToString(envelope).getBytes(StandardCharsets.UTF_8);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
        byte[] cipherBytes = cipher.doFinal(plainBytes);

        byte[] combined = new byte[iv.length + cipherBytes.length];
        System.arraycopy(iv, 0, combined, 0, iv.length);
        System.arraycopy(cipherBytes, 0, combined, iv.length, cipherBytes.length);
        return "E1:" + Base64.encodeToString(combined, Base64.NO_WRAP);
    }

    public RelayEnvelope decryptEnvelope(String familyCode, String rawMessage) {
        if (rawMessage == null || !rawMessage.startsWith("E1:")) return null;
        try {
            SecretKeySpec key = deriveAesKey(familyCode);
            byte[] combined = Base64.decode(rawMessage.substring(3), Base64.DEFAULT);
            if (combined.length < 13) return null;
            byte[] iv = Arrays.copyOfRange(combined, 0, 12);
            byte[] cipherBytes = Arrays.copyOfRange(combined, 12, combined.length);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] plainBytes = cipher.doFinal(cipherBytes);
            return JsonCodec.relayEnvelopeFromString(new String(plainBytes, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

    public boolean publishRelayMessage(String topic, String encryptedBody) {
        Request request = new Request.Builder()
                .url(BabyCareConstants.RELAY_BASE_URL + "/" + topic)
                .post(RequestBody.create(encryptedBody, MEDIA_TEXT_PLAIN))
                .build();
        try (Response response = shortClient.newCall(request).execute()) {
            return response.isSuccessful();
        } catch (Exception e) {
            return false;
        }
    }

    public static final class PollResult {
        public final boolean success;
        public final List<String> messages;

        public PollResult(boolean success, List<String> messages) {
            this.success = success;
            this.messages = messages;
        }
    }

    public PollResult pollRelayMessages(String topic, String since) {
        List<String> messages = new ArrayList<>();
        Request request = new Request.Builder()
                .url(BabyCareConstants.RELAY_BASE_URL + "/" + topic + "/json?poll=1&since=" + since)
                .header("Cache-Control", "no-store")
                .get()
                .build();
        try (Response response = shortClient.newCall(request).execute()) {
            if (!response.isSuccessful()) return new PollResult(false, messages);
            ResponseBody body = response.body();
            if (body == null) return new PollResult(true, messages);
            String raw = body.string();
            String[] lines = raw.split("\\r?\\n");
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) continue;
                try {
                    JSONObject obj = new JSONObject(trimmed);
                    if ("message".equals(obj.optString("event")) && obj.has("message")) {
                        String msg = obj.optString("message", "");
                        if (!msg.isEmpty()) messages.add(msg);
                    }
                } catch (Exception ignored) {
                }
            }
            return new PollResult(true, messages);
        } catch (Exception ignored) {
            return new PollResult(false, messages);
        }
    }

    public CloseableHandle openSseStream(String topic, SseListener listener) {
        Request request = new Request.Builder()
                .url(BabyCareConstants.RELAY_BASE_URL + "/" + topic + "/sse")
                .header("Accept", "text/event-stream")
                .get()
                .build();
        Call call = sseClient.newCall(request);
        Thread thread = new Thread(() -> {
            try (Response response = call.execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    listener.onError();
                    return;
                }
                listener.onOpen();
                InputStream stream = response.body().byteStream();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String trimmed = line.trim();
                        if (trimmed.startsWith("data:")) {
                            String dataJson = trimmed.substring(5).trim();
                            try {
                                JSONObject obj = new JSONObject(dataJson);
                                if ("message".equals(obj.optString("event"))) {
                                    String msg = obj.optString("message", "");
                                    if (!msg.isEmpty()) listener.onMessage(msg);
                                }
                            } catch (Exception ignored) {
                            }
                        }
                    }
                }
                if (!call.isCanceled()) listener.onError();
            } catch (Exception e) {
                if (!call.isCanceled()) listener.onError();
            }
        });
        thread.setDaemon(true);
        thread.start();
        return call::cancel;
    }
}
