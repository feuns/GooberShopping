package com.example.grocery.data;

import android.util.Base64;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Minimal GitHub "Contents" API client (no third-party libraries). */
public class GitHubClient {

    public static class ApiException extends IOException {
        public final int code;
        public ApiException(int code) {
            super("HTTP " + code);
            this.code = code;
        }
    }

    public static class Response {
        public int code;
        public String body;
        public byte[] bytes;
        public String etag;
    }

    private final String owner, repo, branch, token;

    public GitHubClient(String owner, String repo, String branch, String token) {
        this.owner = owner;
        this.repo = repo;
        this.branch = branch;
        this.token = token;
    }

    /** List a folder. Pass the previous ETag to get a cheap 304 when nothing changed. */
    public Response listDir(String dir, String etag) throws IOException {
        return request("GET", dir, null, etag, false);
    }

    /** Get one file (JSON with base64 content + sha). */
    public Response getFile(String path) throws IOException {
        return request("GET", path, null, null, false);
    }

    /** Download raw bytes (used for receipt images). */
    public byte[] getRaw(String path) throws IOException {
        Response r = request("GET", path, null, null, true);
        if (r.code != 200 || r.bytes == null) throw new ApiException(r.code);
        return r.bytes;
    }

    /** Create or update a file. sha == null creates; otherwise it must match the current sha. */
    public Response putFile(String path, byte[] content, String sha, String message) throws IOException {
        try {
            JSONObject body = new JSONObject();
            body.put("message", message);
            body.put("content", Base64.encodeToString(content, Base64.NO_WRAP));
            body.put("branch", branch);
            if (sha != null) body.put("sha", sha);
            return request("PUT", path, body.toString().getBytes(StandardCharsets.UTF_8), null, false);
        } catch (JSONException e) {
            throw new IOException(e);
        }
    }

    private Response request(String method, String path, byte[] body, String etag, boolean raw) throws IOException {
        String u = "https://api.github.com/repos/" + owner + "/" + repo + "/contents/" + path;
        if (method.equals("GET")) u += "?ref=" + URLEncoder.encode(branch, "UTF-8");
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        try {
            c.setRequestMethod(method);
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setUseCaches(false);
            c.setRequestProperty("Authorization", "Bearer " + token);
            c.setRequestProperty("Accept", raw ? "application/vnd.github.raw+json" : "application/vnd.github+json");
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            c.setRequestProperty("User-Agent", "SharedGroceriesApp");
            if (etag != null) c.setRequestProperty("If-None-Match", etag);
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                try (OutputStream os = c.getOutputStream()) {
                    os.write(body);
                }
            }
            Response r = new Response();
            r.code = c.getResponseCode();
            r.etag = c.getHeaderField("ETag");
            if (r.code != 304) {
                InputStream in = r.code >= 400 ? c.getErrorStream() : c.getInputStream();
                if (in != null) {
                    try {
                        r.bytes = IoUtil.readAll(in);
                    } finally {
                        in.close();
                    }
                    if (!raw || r.code >= 400) r.body = new String(r.bytes, StandardCharsets.UTF_8);
                }
            }
            return r;
        } finally {
            c.disconnect();
        }
    }
}
