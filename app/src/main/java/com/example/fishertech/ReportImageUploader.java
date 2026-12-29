package com.example.fishertech;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.URI;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ReportImageUploader {
    private static final String SUPABASE_URL = "https://kwjlpljmxffittpkhbyz.supabase.co";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public interface Callback {
        void onSuccess(String publicUrl);
        void onFailure(String message);
    }

    public interface DeleteCallback {
        void onSuccess();
        void onFailure(int statusCode, String message);
    }

    private ReportImageUploader() {
    }

    public static void upload(ContentResolver contentResolver, Uri imageUri, String role,
                              String uid, long timestamp, Callback callback) {
        EXECUTOR.execute(() -> {
            try {
                if (BuildConfig.SUPABASE_ANON_KEY.trim().isEmpty()) {
                    throw new IOException("Supabase API key is not configured.");
                }

                byte[] imageBytes = compressToJpeg(contentResolver, imageUri);
                String objectPath = "reports/" + role + "/" + uid + "/" + timestamp + ".jpg";
                String encodedPath = objectPath.replace(" ", "%20");
                String uploadUrl = SUPABASE_URL + "/storage/v1/object/report-images/" + encodedPath;
                String publicUrl = SUPABASE_URL
                        + "/storage/v1/object/public/report-images/" + encodedPath;

                HttpURLConnection connection = (HttpURLConnection) new URL(uploadUrl).openConnection();
                try {
                    connection.setRequestMethod("POST");
                    connection.setConnectTimeout(15000);
                    connection.setReadTimeout(30000);
                    connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY);
                    connection.setRequestProperty(
                            "Authorization", "Bearer " + BuildConfig.SUPABASE_ANON_KEY);
                    connection.setRequestProperty("Content-Type", "image/jpeg");
                    connection.setRequestProperty("x-upsert", "true");
                    connection.setDoOutput(true);

                    try (OutputStream output = connection.getOutputStream()) {
                        output.write(imageBytes);
                    }

                    int responseCode = connection.getResponseCode();
                    if (responseCode != HttpURLConnection.HTTP_OK
                            && responseCode != HttpURLConnection.HTTP_CREATED) {
                        throw new IOException("Supabase upload failed (" + responseCode + "): "
                                + readError(connection));
                    }
                } finally {
                    connection.disconnect();
                }
                MAIN_HANDLER.post(() -> callback.onSuccess(publicUrl));
            } catch (Exception exception) {
                String message = exception.getMessage();
                MAIN_HANDLER.post(() -> callback.onFailure(
                        message != null ? message : "Unable to upload the selected image."));
            }
        });
    }

    public static void deleteByPublicUrl(String imageUrl, DeleteCallback callback) {
        EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            try {
                if (BuildConfig.SUPABASE_ANON_KEY.trim().isEmpty()) {
                    throw new IOException("Supabase API key is not configured.");
                }

                String objectPath = objectPathFromPublicUrl(imageUrl);
                String encodedPath = encodeObjectPath(objectPath);
                URL deleteUrl = new URL(SUPABASE_URL
                        + "/storage/v1/object/report-images/" + encodedPath);
                connection = (HttpURLConnection) deleteUrl.openConnection();
                connection.setRequestMethod("DELETE");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY);
                connection.setRequestProperty(
                        "Authorization", "Bearer " + BuildConfig.SUPABASE_ANON_KEY);

                int responseCode = connection.getResponseCode();
                if ((responseCode >= HttpURLConnection.HTTP_OK && responseCode < 300)
                        || responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                    MAIN_HANDLER.post(callback::onSuccess);
                } else {
                    String details = readError(connection);
                    MAIN_HANDLER.post(() -> callback.onFailure(responseCode,
                            "Supabase image deletion failed (" + responseCode + "): " + details));
                }
            } catch (Exception exception) {
                String message = exception.getMessage();
                MAIN_HANDLER.post(() -> callback.onFailure(-1,
                        message != null ? message : "Unable to delete the report image."));
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private static String objectPathFromPublicUrl(String imageUrl) throws IOException {
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            throw new IOException("Report image URL is empty.");
        }
        try {
            URI uri = URI.create(imageUrl);
            String prefix = "/storage/v1/object/public/report-images/";
            String encodedPath = uri.getRawPath();
            int marker = encodedPath != null ? encodedPath.indexOf(prefix) : -1;
            if (marker < 0) throw new IOException("URL is not a public report image.");

            String objectPath = Uri.decode(encodedPath.substring(marker + prefix.length()));
            if (objectPath.trim().isEmpty()) throw new IOException("Report image path is empty.");
            for (String segment : objectPath.split("/")) {
                if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
                    throw new IOException("Report image URL contains an invalid object path.");
                }
            }
            return objectPath;
        } catch (IllegalArgumentException exception) {
            throw new IOException("Report image URL is invalid.", exception);
        }
    }

    private static String encodeObjectPath(String objectPath) {
        String[] segments = objectPath.split("/");
        List<String> encodedSegments = new ArrayList<>(segments.length);
        for (String segment : segments) {
            encodedSegments.add(Uri.encode(segment));
        }
        return String.join("/", encodedSegments);
    }

    private static byte[] compressToJpeg(ContentResolver resolver, Uri imageUri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = resolver.openInputStream(imageUri)) {
            if (input == null) throw new IOException("Unable to read the selected image.");
            BitmapFactory.decodeStream(input, null, bounds);
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (bounds.outWidth / options.inSampleSize > 1600
                || bounds.outHeight / options.inSampleSize > 1600) {
            options.inSampleSize *= 2;
        }

        Bitmap bitmap;
        try (InputStream input = resolver.openInputStream(imageUri)) {
            if (input == null) throw new IOException("Unable to read the selected image.");
            bitmap = BitmapFactory.decodeStream(input, null, options);
        }
        if (bitmap == null) throw new IOException("The selected file is not a readable image.");

        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)) {
                throw new IOException("Unable to compress the selected image.");
            }
            return output.toByteArray();
        } finally {
            bitmap.recycle();
        }
    }

    private static String readError(HttpURLConnection connection) throws IOException {
        InputStream errorStream = connection.getErrorStream();
        if (errorStream == null) return "No details returned.";
        StringBuilder error = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(errorStream))) {
            String line;
            while ((line = reader.readLine()) != null) {
                error.append(line);
            }
        }
        return error.toString();
    }
}
