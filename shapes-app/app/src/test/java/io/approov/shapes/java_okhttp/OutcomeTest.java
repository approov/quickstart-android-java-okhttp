package io.approov.shapes.java_okhttp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.UnknownHostException;

import javax.net.ssl.SSLPeerUnverifiedException;

import io.approov.service.okhttp.ApproovException;
import io.approov.service.okhttp.ApproovNetworkException;
import io.approov.service.okhttp.ApproovRejectionException;

public class OutcomeTest {
    private static final String ID = "6e91b433-a320-444d-99fb-31a61410ed39";

    @Test
    public void pathIgnoresTrailingSlash() {
        assertEquals("/v1/shapes", Outcome.pathOf("https://shapes.approov.io/v1/shapes/"));
        assertEquals("/v3/shapes", Outcome.pathOf("https://shapes.approov.io/v3/shapes"));
        assertEquals("/hello", Outcome.pathOf("https://shapes.approov.io/hello"));
    }

    @Test
    public void helloIsConnected() {
        Outcome o = Outcome.fromResponse(true, 200, "Hello, World!", ID);
        assertEquals(Outcome.Graphic.HELLO, o.graphic);
        assertEquals("200", o.pill);
        assertEquals("Connected", o.title);
        assertEquals("The app reached shapes.approov.io.", o.body);
        assertEquals(ID, o.requestId);
        assertEquals("Shapes GET /hello 200 - " + ID, o.logLine("/hello"));
    }

    @Test
    public void shapeShowsNameAndStatus() {
        Outcome o = Outcome.fromResponse(false, 200,
                "{\"shape\":\"Circle\",\"status\":\"Circle (approoved and api key valid)\","
                        + "\"message_signature\":{\"install\":\"valid\"}}", ID);
        assertEquals(Outcome.Graphic.CIRCLE, o.graphic);
        assertEquals(Outcome.Tone.OK, o.tone);
        assertEquals("Circle", o.title);
        assertEquals("Circle (approoved and api key valid)", o.body);
        assertEquals("valid", o.installSignature);
        assertEquals("Shapes GET /v5/shapes 200 - " + ID, o.logLine("/v5/shapes"));
    }

    @Test
    public void unknownShapeShowsValueAsSent() {
        Outcome o = Outcome.fromResponse(false, 200, "{\"shape\":\"Hexagon\",\"status\":\"Hexagon\"}", null);
        assertEquals(Outcome.Graphic.IDLE, o.graphic);
        assertEquals("Hexagon", o.title);
        assertEquals("Unknown shape", o.body);
    }

    @Test
    public void rejectionUsesErrorObject() {
        String body = "{\"status\":\"missing approov token\",\"error\":{\"stage\":\"approov_token\","
                + "\"code\":\"token_missing\",\"reason\":\"the request has no Approov-Token header\","
                + "\"hint\":\"Add the token.\",\"request_id\":\"" + ID + "\"}}";
        Outcome o = Outcome.fromResponse(false, 400, body, "other");
        assertEquals(Outcome.Graphic.REJECTED, o.graphic);
        assertEquals(Outcome.Tone.ERROR, o.tone);
        assertEquals("400", o.pill);
        assertEquals("token_missing", o.code);
        assertEquals("The request has no Approov-Token header", o.title);
        assertNull(o.body);
        assertEquals("Add the token.", o.hint);
        assertEquals(ID, o.requestId);
        assertEquals("Shapes GET /v3/shapes 400 token_missing " + ID, o.logLine("/v3/shapes"));
    }

    @Test
    public void rejectionWithoutErrorUsesStatus() {
        Outcome o = Outcome.fromResponse(false, 400, "{\"status\":\"invalid api key\"}", ID);
        assertEquals("invalid api key", o.title);
        assertNull(o.code);
        assertEquals(ID, o.requestId);
        assertEquals("Check that the URL is https://shapes.approov.io and nothing between the app and the API "
                + "blocks the request.", o.hint);
    }

    @Test
    public void rejectionThatIsNotJson() {
        Outcome o = Outcome.fromResponse(false, 404, "Not Found", null);
        assertEquals("Request rejected", o.title);
        assertEquals("Shapes GET /v9/shapes 404 - -", o.logLine("/v9/shapes"));
    }

    @Test
    public void serverError() {
        Outcome o = Outcome.fromResponse(false, 502, "<html>", ID);
        assertEquals(Outcome.Graphic.REJECTED, o.graphic);
        assertEquals("The server failed", o.title);
        assertEquals("Try again. If it keeps failing, send the request ID to Approov support.", o.hint);
        assertEquals(ID, o.requestId);
    }

    @Test
    public void noResponse() {
        Outcome o = Outcome.fromFailure(new UnknownHostException("Unable to resolve host \"shapes.approov.io\""));
        assertEquals(Outcome.Graphic.OFFLINE, o.graphic);
        assertEquals(Outcome.Tone.NETWORK, o.tone);
        assertEquals("No response", o.pill);
        assertEquals("Couldn't reach the server", o.title);
        assertEquals("Unable to resolve host \"shapes.approov.io\"", o.body);
        assertEquals("Check that the device is online and the URL is https://shapes.approov.io. A proxy can also "
                + "cause this.", o.hint);
        assertEquals("Shapes GET /v1/shapes no-response - -", o.logLine("/v1/shapes"));
    }

    @Test
    public void timeout() {
        Outcome o = Outcome.fromFailure(new InterruptedIOException("timeout"));
        assertEquals("No response", o.pill);
        assertEquals("The request timed out after 15 seconds.", o.body);
    }

    @Test
    public void pinning() {
        Outcome o = Outcome.fromFailure(new SSLPeerUnverifiedException("Certificate pinning failure"));
        assertEquals("Not sent", o.pill);
        assertEquals(Outcome.Graphic.REJECTED, o.graphic);
        assertEquals("The connection failed Approov's pinning check", o.title);
        assertEquals("Shapes GET /v3/shapes not-sent - -", o.logLine("/v3/shapes"));
    }

    @Test
    public void approovRejection() {
        Outcome o = Outcome.fromFailure(new ApproovRejectionException("rejected", "ABCDEFGHIJ", "rooted"));
        assertEquals(Outcome.Graphic.REJECTED, o.graphic);
        assertEquals("Not sent", o.pill);
        assertEquals("The device failed Approov's checks", o.title);
        assertEquals("rejected", o.body);
        assertEquals("ARC: ABCDEFGHIJ. Rejection reasons: rooted. Send the ARC to Approov support to find out why.",
                o.hint);
    }

    @Test
    public void approovRejectionWithoutReasons() {
        Outcome o = Outcome.fromFailure(new IOException("wrapped",
                new ApproovRejectionException("rejected", "ABCDEFGHIJ", null)));
        assertEquals("The device failed Approov's checks", o.title);
        assertEquals("ARC: ABCDEFGHIJ. Send the ARC to Approov support to find out why.", o.hint);
    }

    @Test
    public void approovNetwork() {
        Outcome o = Outcome.fromFailure(new ApproovNetworkException("no network"));
        assertEquals(Outcome.Graphic.OFFLINE, o.graphic);
        assertEquals(Outcome.Tone.NETWORK, o.tone);
        assertEquals("Not sent", o.pill);
        assertEquals("Approov couldn't reach its service", o.title);
        assertEquals("Check that the device is online, then try again.", o.hint);
    }

    @Test
    public void approovOther() {
        Outcome o = Outcome.fromFailure(new ApproovException("not initialized"));
        assertEquals("Approov isn't set up correctly", o.title);
        assertEquals("not initialized", o.body);
    }

    @Test
    public void plainIOExceptionIsNoResponse() {
        assertEquals("No response", Outcome.fromFailure(new IOException("closed")).pill);
    }
}
