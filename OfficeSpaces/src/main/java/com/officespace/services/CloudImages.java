package com.officespace.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class CloudImages {
    private final String account;
    private final String key;
    private final String secret;
    private RestClient http = DemoHttp.client();

    CloudImages(@Value("${CLOUDINARY_CLOUD_NAME:}") String account,
                @Value("${CLOUDINARY_API_KEY:}") String key,
                @Value("${CLOUDINARY_API_SECRET:}") String secret) {
        this.account = account;
        this.key = key;
        this.secret = secret;
    }

    private String prefix() {
        return "https://res.cloudinary.com/" + account + "/image/upload/";
    }

    String upload(byte[] bytes, String extension) {
        String id = "spacehub/" + UUID.randomUUID();
        var result = call(id, new ByteArrayResource(bytes) {
            public String getFilename() { return "image." + extension; }
        });
        String url = result.path("secure_url").asText();
        if (!url.startsWith(prefix()) || !id.equals(result.path("public_id").asText()))
            throw new IllegalStateException("Unexpected image response");
        return url;
    }

    void delete(String url) {
        if (!url.startsWith(prefix())) throw new IllegalArgumentException("Unknown image account");
        String id = url.substring(prefix().length()).replaceFirst("^v[0-9]+/", "").replaceFirst("[.][a-zA-Z0-9]+$", "");
        if (!id.matches("spacehub/[a-f0-9-]{36}")) throw new IllegalArgumentException("Unknown image");
        String result = call(id, null).path("result").asText();
        if (!"ok".equals(result) && !"not found".equals(result))
            throw new IllegalStateException("Image deletion failed");
    }

    private com.fasterxml.jackson.databind.JsonNode call(String id, ByteArrayResource file) {
        if (!account.matches("[a-zA-Z0-9_-]+") || key.isBlank() || secret.isBlank())
            throw new IllegalStateException("Image storage unavailable");
        String time = Long.toString(Instant.now().getEpochSecond());
        String signed = "public_id=" + id + "&timestamp=" + time + secret;
        var form = new LinkedMultiValueMap<String,Object>();
        try {
            form.add("signature", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(signed.getBytes(StandardCharsets.UTF_8))));
            form.add("api_key", key);
            form.add("public_id", id);
            form.add("timestamp", time);
            if (file != null) form.add("file", file);
            var result = http.post().uri("https://api.cloudinary.com/v1_1/" + account + "/image/" +
                    (file == null ? "destroy" : "upload"))
                .contentType(MediaType.MULTIPART_FORM_DATA).body(form).retrieve()
                .body(com.fasterxml.jackson.databind.JsonNode.class);
            if (result == null) throw new IllegalStateException("Missing image response");
            return result;
        } catch (NoSuchAlgorithmException | RestClientException ex) {
            throw new IllegalStateException("Image storage request failed");
        }
    }
}
