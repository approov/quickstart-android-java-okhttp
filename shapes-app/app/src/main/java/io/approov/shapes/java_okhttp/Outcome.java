//
// MIT License
//
// Copyright (c) 2016-present, Approov Ltd.
//
// Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files
// (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge,
// publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so,
// subject to the following conditions:
//
// The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.
//
// THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
// MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR
// ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH
// THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.

package io.approov.shapes.java_okhttp;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.InterruptedIOException;
import java.io.Serializable;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.net.ssl.SSLPeerUnverifiedException;

/**
 * What the app shows after one request: the stage graphic and the result card. This class has no Android UI, so
 * the JVM tests can check every state.
 */
public final class Outcome implements Serializable {
    private static final long serialVersionUID = 1L;

    /** The colour of the status pill: 2xx, 4xx and 5xx, or no response. */
    public enum Tone { OK, ERROR, NETWORK }

    /** The graphic on the stage. */
    public enum Graphic { IDLE, HELLO, CIRCLE, SQUARE, TRIANGLE, RECTANGLE, REJECTED, OFFLINE }

    /** Each request gives up after this many seconds. */
    public static final long TIMEOUT_SECONDS = 15;

    static final String HINT_NO_ERROR = "Check that the URL is https://shapes.approov.io and nothing between the app and the API blocks the request.";
    static final String HINT_SERVER = "Try again. If it keeps failing, send the request ID to Approov support.";
    static final String HINT_NO_RESPONSE = "Check that the device is online and the URL is https://shapes.approov.io. A proxy can also cause this.";
    static final String HINT_APPROOV_NETWORK = "Check that the device is online, then try again.";
    static final String HINT_PINNING = "A proxy such as Charles or mitmproxy is intercepting the traffic, or the API's certificate changed. Turn the proxy off and try again.";
    static final String HINT_SETUP = "Check the Approov setup steps in this quickstart's README: the config string, and that the SDK starts before the first request.";

    public final Graphic graphic;
    public final String pill;
    public final Tone tone;
    public final String title;
    public final String code;
    public final String body;
    public final String hint;
    public final String requestId;
    /** The HTTP status, or "no-response" or "not-sent", for the log line. */
    public final String logStatus;
    /** True for a response to a shape request. */
    public final boolean isShape;
    /** message_signature.install from a shape response, if it had one. */
    public final String installSignature;

    Outcome(Graphic graphic, String pill, Tone tone, String title, String code, String body, String hint,
            String requestId, String logStatus, boolean isShape, String installSignature) {
        this.graphic = graphic;
        this.pill = pill;
        this.tone = tone;
        this.title = title;
        this.code = code;
        this.body = body;
        this.hint = hint;
        this.requestId = requestId;
        this.logStatus = logStatus;
        this.isShape = isShape;
        this.installSignature = installSignature;
    }

    /**
     * The log line developers paste into support tickets, for example
     * "Shapes GET /v3/shapes 400 token_missing 6e91b433-a320-444d-99fb-31a61410ed39".
     */
    public String logLine(String path) {
        return "Shapes GET " + path + " " + logStatus + " " + orDash(code) + " " + orDash(requestId);
    }

    /** The path of a URL without a trailing slash, for example "/v3/shapes". */
    public static String pathOf(String url) {
        String path;
        try {
            path = new URI(url).getPath();
        } catch (URISyntaxException e) {
            path = null;
        }
        if (path == null) path = "";
        while (path.endsWith("/")) path = path.substring(0, path.length() - 1);
        return path.isEmpty() ? "/" : path;
    }

    /**
     * Turns a response from the Shapes API into an outcome. The body is read whatever the status: shape, status and
     * message_signature on success, and the error object on a rejection.
     *
     * @param requestIdHeader the X-Request-ID response header, used when the body has no request ID
     */
    public static Outcome fromResponse(boolean hello, int status, String body, String requestIdHeader) {
        JSONObject json = parseObject(body);
        JSONObject error = json != null ? json.optJSONObject("error") : null;
        String requestId = string(error, "request_id");
        if (requestId == null) requestId = nonBlank(requestIdHeader);
        String pill = Integer.toString(status);

        if (status >= 200 && status <= 299) {
            if (hello) {
                return new Outcome(Graphic.HELLO, pill, Tone.OK, "Connected", null,
                        "The app reached shapes.approov.io.", null, requestId, pill, false, null);
            }
            String shape = string(json, "shape");
            Graphic graphic = shapeGraphic(shape);
            String install = string(json != null ? json.optJSONObject("message_signature") : null, "install");
            if (graphic != null) {
                return new Outcome(graphic, pill, Tone.OK, shape, null, string(json, "status"), null, requestId,
                        pill, true, install);
            }
            return new Outcome(Graphic.IDLE, pill, Tone.OK, shape != null ? shape : "Unknown shape", null,
                    shape != null ? "Unknown shape" : null, null, requestId, pill, true, install);
        }

        if (status >= 500) {
            return new Outcome(Graphic.REJECTED, pill, Tone.ERROR, "The server failed", string(error, "code"), null,
                    HINT_SERVER, requestId, pill, false, null);
        }

        if (error != null) {
            String reason = string(error, "reason");
            String title = reason != null
                    ? reason.substring(0, 1).toUpperCase(Locale.ROOT) + reason.substring(1)
                    : "Request rejected";
            return new Outcome(Graphic.REJECTED, pill, Tone.ERROR, title, string(error, "code"), null,
                    string(error, "hint"), requestId, pill, false, null);
        }
        String statusText = string(json, "status");
        return new Outcome(Graphic.REJECTED, pill, Tone.ERROR, statusText != null ? statusText : "Request rejected", null,
                null, HINT_NO_ERROR, requestId, pill, false, null);
    }

    /**
     * Turns a request that got no response into an outcome. Approov errors are matched by class name, so this file
     * builds before the Approov service layer is added to the app.
     */
    public static Outcome fromFailure(Throwable e) {
        List<Throwable> causes = causes(e);
        for (Throwable t : causes) {
            if (t instanceof SSLPeerUnverifiedException) {
                return notSent(Graphic.REJECTED, Tone.ERROR, "The connection failed Approov's pinning check",
                        message(e), HINT_PINNING);
            }
        }

        // the most specific Approov exception in the chain
        Throwable approov = null;
        int approovKind = Integer.MAX_VALUE;
        for (Throwable t : causes) {
            int kind = approovKind(t);
            if (kind < approovKind) {
                approovKind = kind;
                approov = t;
            }
        }
        if (approov != null) {
            switch (approovKind) {
                case APPROOV_REJECTION: {
                    String arc = call(approov, "getARC");
                    String reasons = call(approov, "getRejectionReasons");
                    StringBuilder hint = new StringBuilder("ARC: ").append(arc != null ? arc : "-").append(". ");
                    if (reasons != null) hint.append("Rejection reasons: ").append(reasons).append(". ");
                    hint.append("Send the ARC to Approov support to find out why.");
                    String body = nonBlank(approov.getMessage());
                    return notSent(Graphic.REJECTED, Tone.ERROR, "The device failed Approov's checks",
                            body != null ? body : message(e), hint.toString());
                }
                case APPROOV_NETWORK:
                    return notSent(Graphic.OFFLINE, Tone.NETWORK, "Approov couldn't reach its service",
                            message(e), HINT_APPROOV_NETWORK);
                default:
                    return notSent(Graphic.REJECTED, Tone.ERROR, "Approov isn't set up correctly",
                            message(e), HINT_SETUP);
            }
        }

        String body = e instanceof InterruptedIOException
                ? "The request timed out after " + TIMEOUT_SECONDS + " seconds."
                : message(e);
        return new Outcome(Graphic.OFFLINE, "No response", Tone.NETWORK, "Couldn't reach the server", null, body,
                HINT_NO_RESPONSE, null, "no-response", false, null);
    }

    private static Outcome notSent(Graphic graphic, Tone tone, String title, String body, String hint) {
        return new Outcome(graphic, "Not sent", tone, title, null, body, hint, null, "not-sent", false, null);
    }

    private static Graphic shapeGraphic(String shape) {
        if (shape == null) return null;
        switch (shape.toLowerCase(Locale.ROOT)) {
            case "circle": return Graphic.CIRCLE;
            case "square": return Graphic.SQUARE;
            case "triangle": return Graphic.TRIANGLE;
            case "rectangle": return Graphic.RECTANGLE;
            default: return null;
        }
    }

    // The Approov service layer exceptions, most specific first
    private static final int APPROOV_REJECTION = 0;
    private static final int APPROOV_NETWORK = 1;
    private static final int APPROOV_OTHER = 2;

    private static int approovKind(Throwable t) {
        for (Class<?> c = t.getClass(); c != null; c = c.getSuperclass()) {
            switch (c.getName()) {
                case "io.approov.service.okhttp.ApproovRejectionException": return APPROOV_REJECTION;
                case "io.approov.service.okhttp.ApproovNetworkException": return APPROOV_NETWORK;
                case "io.approov.service.okhttp.ApproovException": return APPROOV_OTHER;
                default: break;
            }
        }
        return Integer.MAX_VALUE;
    }

    private static List<Throwable> causes(Throwable e) {
        List<Throwable> list = new ArrayList<>();
        for (Throwable t = e; t != null && list.size() < 8; t = t.getCause()) list.add(t);
        return list;
    }

    private static String call(Throwable t, String getter) {
        try {
            Method m = t.getClass().getMethod(getter);
            Object value = m.invoke(t);
            return value instanceof String ? nonBlank((String) value) : null;
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    // A body that is not a JSON object counts as having no error object
    private static JSONObject parseObject(String body) {
        if (body == null || body.trim().isEmpty()) return null;
        try {
            return new JSONObject(body);
        } catch (JSONException e) {
            return null;
        }
    }

    private static String string(JSONObject json, String name) {
        if (json == null) return null;
        Object value = json.opt(name);
        return value instanceof String && !((String) value).isEmpty() ? (String) value : null;
    }

    private static String message(Throwable t) {
        String m = nonBlank(t.getMessage());
        return m != null ? m : t.getClass().getSimpleName();
    }

    private static String nonBlank(String s) {
        return s == null || s.trim().isEmpty() ? null : s;
    }

    private static String orDash(String s) {
        return s != null ? s : "-";
    }
}
