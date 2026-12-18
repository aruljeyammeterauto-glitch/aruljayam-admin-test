package com.aruljayam.meterauto.admin;

import android.app.Activity;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SupabaseStorageHelper {

    private static final String BUCKET =
        "aruljayam-driver-documents";

    private static final long MAX_SIZE =
        5L * 1024L * 1024L;

    private final Activity activity;
    private final String projectUrl;
    private final String publishableKey;

    private final ExecutorService executor =
        Executors.newSingleThreadExecutor();

    private final Handler handler =
        new Handler(Looper.getMainLooper());

    public interface Callback {
        void onSuccess(String result);
        void onError(String error);
    }

    public SupabaseStorageHelper(
        Activity activity,
        String url,
        String key
    ) {
        this.activity = activity;
        this.projectUrl = url.replaceAll("/+$", "");
        this.publishableKey = key;
    }

    private void success(Callback cb, String result) {
        handler.post(() -> cb.onSuccess(result));
    }

    private void error(Callback cb, String message) {
        handler.post(() -> cb.onError(message));
    }

    private void withToken(
        Callback cb,
        java.util.function.Consumer<String> action
    ) {
        FirebaseUser user =
            FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            error(cb, "ADMIN LOGIN REQUIRED");
            return;
        }

        user.getIdToken(true)
            .addOnSuccessListener(result -> {
                String token = result.getToken();

                if (token == null || token.isEmpty()) {
                    error(cb, "TOKEN NOT AVAILABLE");
                    return;
                }

                action.accept(token);
            })
            .addOnFailureListener(e ->
                error(cb, "AUTH TOKEN FAILED")
            );
    }

    private String encodePath(String path)
        throws Exception {

        StringBuilder result = new StringBuilder();

        for (String part : path.split("/")) {

            if (part.isEmpty()
                || part.equals(".")
                || part.equals("..")) {

                throw new Exception("INVALID PATH");
            }

            if (result.length() > 0) {
                result.append("/");
            }

            result.append(
                URLEncoder.encode(part, "UTF-8")
                    .replace("+", "%20")
            );
        }

        return result.toString();
    }

    private HttpURLConnection connect(
        String endpoint,
        String method,
        String token
    ) throws Exception {

        URL url = new URL(projectUrl + endpoint);

        HttpURLConnection connection =
            (HttpURLConnection) url.openConnection();

        connection.setRequestMethod(method);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);

        connection.setRequestProperty(
            "apikey",
            publishableKey
        );

        connection.setRequestProperty(
            "Authorization",
            "Bearer " + token
        );

        return connection;
    }

    public void upload(
        Uri uri,
        String driverId,
        String category,
        Callback callback
    ) {

        if (uri == null || driverId == null
            || driverId.trim().isEmpty()) {

            error(callback, "INVALID FILE OR DRIVER");
            return;
        }

        if (!category.equals("photo")
            && !category.equals("documents")) {

            error(callback, "INVALID CATEGORY");
            return;
        }

        String mime =
            activity.getContentResolver().getType(uri);

        if (mime == null) {
            error(callback, "UNKNOWN FILE TYPE");
            return;
        }

        boolean image =
            mime.equals("image/jpeg")
            || mime.equals("image/png")
            || mime.equals("image/webp");

        boolean pdf =
            mime.equals("application/pdf");

        if (!image && !pdf) {
            error(callback, "INVALID FILE TYPE");
            return;
        }

        if (category.equals("photo") && !image) {
            error(callback, "PHOTO MUST BE IMAGE");
            return;
        }

        String extension =
            mime.equals("application/pdf") ? ".pdf" :
            mime.equals("image/png") ? ".png" :
            mime.equals("image/webp") ? ".webp" :
            ".jpg";

        String path =
            category + "/" +
            driverId + "/" +
            System.currentTimeMillis() +
            extension;

        withToken(callback, token -> {

            executor.execute(() -> {

                HttpURLConnection connection = null;

                try {

                    String endpoint =
                        "/storage/v1/object/" +
                        BUCKET + "/" +
                        encodePath(path);

                    connection =
                        connect(endpoint, "POST", token);

                    connection.setDoOutput(true);

                    connection.setRequestProperty(
                        "Content-Type",
                        mime
                    );

                    connection.setChunkedStreamingMode(8192);

                    long size = 0;

                    try (
                        InputStream input =
                            activity.getContentResolver()
                                .openInputStream(uri);

                        OutputStream output =
                            connection.getOutputStream()
                    ) {

                        if (input == null) {
                            throw new Exception("FILE NOT FOUND");
                        }

                        byte[] buffer = new byte[8192];
                        int count;

                        while ((count = input.read(buffer)) != -1) {

                            size += count;

                            if (size > MAX_SIZE) {
                                throw new Exception(
                                    "FILE EXCEEDS 5 MB"
                                );
                            }

                            output.write(buffer, 0, count);
                        }
                    }

                    int status =
                        connection.getResponseCode();

                    if (status >= 200 && status < 300) {
                        success(callback, path);
                    } else {
                        error(
                            callback,
                            "UPLOAD FAILED HTTP " + status
                        );
                    }

                } catch (Exception e) {

                    error(callback, e.getMessage());

                } finally {

                    if (connection != null) {
                        connection.disconnect();
                    }
                }
            });
        });
    }

    public void getSignedUrl(
        String path,
        Callback callback
    ) {

        withToken(callback, token -> {

            executor.execute(() -> {

                HttpURLConnection connection = null;

                try {

                    String endpoint =
                        "/storage/v1/object/sign/" +
                        BUCKET + "/" +
                        encodePath(path);

                    connection =
                        connect(endpoint, "POST", token);

                    connection.setDoOutput(true);

                    connection.setRequestProperty(
                        "Content-Type",
                        "application/json"
                    );

                    byte[] body =
                        "{\"expiresIn\":60}".getBytes(
                            StandardCharsets.UTF_8
                        );

                    try (
                        OutputStream output =
                            connection.getOutputStream()
                    ) {
                        output.write(body);
                    }

                    int status =
                        connection.getResponseCode();

                    if (status < 200 || status >= 300) {
                        error(
                            callback,
                            "VIEW FAILED HTTP " + status
                        );
                        return;
                    }

                    ByteArrayOutputStream bytes =
                        new ByteArrayOutputStream();

                    try (
                        InputStream input =
                            connection.getInputStream()
                    ) {

                        byte[] buffer = new byte[4096];
                        int count;

                        while ((count = input.read(buffer)) != -1) {
                            bytes.write(buffer, 0, count);
                        }
                    }

                    JSONObject json = new JSONObject(
                        bytes.toString("UTF-8")
                    );

                    String signed =
                        json.getString("signedURL");

                    String finalUrl;

                    if (signed.startsWith("https://")) {

                        finalUrl = signed;

                    } else if (
                        signed.startsWith("/storage/v1/")
                    ) {

                        finalUrl = projectUrl + signed;

                    } else {

                        finalUrl =
                            projectUrl + "/storage/v1" +
                            (signed.startsWith("/")
                                ? signed
                                : "/" + signed);
                    }

                    success(callback, finalUrl);

                } catch (Exception e) {

                    error(callback, e.getMessage());

                } finally {

                    if (connection != null) {
                        connection.disconnect();
                    }
                }
            });
        });
    }

    public void shutdown() {
        executor.shutdown();
    }
}
