package com.eka.sjlauncher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class XboxLiveAuth {

    private static final String XBL_URL =
            "https://user.auth.xboxlive.com/user/authenticate";

    private static final String XSTS_URL =
            "https://xsts.auth.xboxlive.com/xsts/authorize";

    public static final class XboxTokens {

        public final String userHash;
        public final String xstsToken;
        public final String xuid;

        public XboxTokens(
                String userHash,
                String xstsToken,
                String xuid) {

            this.userHash = userHash;
            this.xstsToken = xstsToken;
            this.xuid = xuid;
        }
    }

    public static XboxTokens authenticate(
            String microsoftXboxAccessToken) throws Exception {

        if (microsoftXboxAccessToken == null
                || microsoftXboxAccessToken.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Microsoft Xbox access token is missing");
        }

        String xboxToken = authenticateXbox(
                microsoftXboxAccessToken.trim());

        return authenticateXsts(xboxToken);
    }

    private static String authenticateXbox(
            String accessToken) throws Exception {

        JSONObject properties = new JSONObject();

        properties.put("AuthMethod", "RPS");
        properties.put(
                "SiteName",
                "user.auth.xboxlive.com");

        String rpsTicket = accessToken.startsWith("d=")
                ? accessToken
                : "d=" + accessToken;

        properties.put("RpsTicket", rpsTicket);

        JSONObject body = new JSONObject();

        body.put("Properties", properties);
        body.put(
                "RelyingParty",
                "http://auth.xboxlive.com");
        body.put("TokenType", "JWT");

        JSONObject response = postJson(XBL_URL, body);

        String token = response.optString("Token", "");

        if (token.isEmpty()) {
            throw new Exception(
                    "Xbox Live token missing in response");
        }

        return token;
    }

    private static XboxTokens authenticateXsts(
            String xboxToken) throws Exception {

        JSONObject properties = new JSONObject();

        properties.put("SandboxId", "RETAIL");
        properties.put(
                "UserTokens",
                new JSONArray().put(xboxToken));

        JSONObject body = new JSONObject();

        body.put("Properties", properties);
        body.put(
                "RelyingParty",
                "rp://api.minecraftservices.com/");
        body.put("TokenType", "JWT");

        JSONObject response = postJson(XSTS_URL, body);

        String token = response.optString("Token", "");

        JSONObject claims =
                response.optJSONObject("DisplayClaims");

        JSONArray users = claims == null
                ? null
                : claims.optJSONArray("xui");

        if (token.isEmpty()) {
            throw new Exception(
                    "XSTS token missing in response");
        }

        if (users == null || users.length() == 0) {
            throw new Exception(
                    "XSTS user claims missing");
        }

        JSONObject user = users.optJSONObject(0);

        if (user == null) {
            throw new Exception(
                    "XSTS user claims invalid");
        }

        String userHash = user.optString("uhs", "");
        String xuid = user.optString("xid", "");

        if (userHash.isEmpty()) {
            throw new Exception(
                    "Xbox user hash missing");
        }

        return new XboxTokens(
                userHash,
                token,
                xuid
        );
    }

    private static JSONObject postJson(
            String urlString,
            JSONObject body) throws Exception {

        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection)
                    new URL(urlString).openConnection();

            connection.setRequestMethod("POST");
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(20000);
            connection.setUseCaches(false);
            connection.setDoInput(true);
            connection.setDoOutput(true);

            connection.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=utf-8");

            connection.setRequestProperty(
                    "Accept",
                    "application/json");

            byte[] data = body.toString()
                    .getBytes(StandardCharsets.UTF_8);

            try (OutputStream output =
                         connection.getOutputStream()) {

                output.write(data);
                output.flush();
            }

            int status = connection.getResponseCode();

            InputStream stream =
                    status >= 200 && status < 300
                            ? connection.getInputStream()
                            : connection.getErrorStream();

            StringBuilder response =
                    new StringBuilder();

            if (stream != null) {

                try (BufferedReader reader =
                             new BufferedReader(
                                     new InputStreamReader(
                                             stream,
                                             StandardCharsets.UTF_8))) {

                    String line;

                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                }
            }

            if (status < 200 || status >= 300) {
                // Authentication response bodies can contain sensitive
                // provider data; keep them out of exceptions and diagnostics.
                throw new Exception(
                        "Xbox authentication failed: HTTP " + status);
            }

            if (response.length() == 0) {
                throw new Exception(
                        "Empty Xbox authentication response");
            }

            return new JSONObject(response.toString());

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private XboxLiveAuth() {
    }
}
