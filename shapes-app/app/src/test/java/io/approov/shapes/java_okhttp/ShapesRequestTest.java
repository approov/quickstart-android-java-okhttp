package io.approov.shapes.java_okhttp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InterruptedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;

public class ShapesRequestTest {
    @Test
    public void everyTimeoutIs15Seconds() {
        OkHttpClient client = ShapesRequest.withTimeout(new OkHttpClient());
        assertEquals(15_000, client.connectTimeoutMillis());
        assertEquals(15_000, client.readTimeoutMillis());
        assertEquals(15_000, client.writeTimeoutMillis());
        assertEquals(15_000, client.callTimeoutMillis());
    }

    @Test
    public void keepsInterceptors() {
        Interceptor interceptor = chain -> chain.proceed(chain.request());
        OkHttpClient client = ShapesRequest.withTimeout(new OkHttpClient.Builder().addInterceptor(interceptor).build());
        assertEquals(1, client.interceptors().size());
        assertSame(interceptor, client.interceptors().get(0));
    }

    // A server that accepts the connection and never answers: the read timeout fires, and the app shows "No response".
    @Test
    public void stalledServerIsNoResponse() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread accepter = new Thread(() -> {
                try {
                    server.accept();
                } catch (IOException ignored) {
                    // closed at the end of the test
                }
            });
            accepter.setDaemon(true);
            accepter.start();
            Request request = new Request.Builder().url("http://127.0.0.1:" + server.getLocalPort() + "/v1/shapes").build();
            long started = System.nanoTime();
            try {
                ShapesRequest.withTimeout(new OkHttpClient(), 1).newCall(request).execute().close();
                fail("expected a timeout");
            } catch (IOException e) {
                long waited = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
                assertTrue(e instanceof InterruptedIOException);
                assertTrue("waited " + waited + " ms", waited >= 900 && waited <= 5_000);
                Outcome o = Outcome.fromFailure(e);
                assertEquals("No response", o.pill);
                assertEquals("The request timed out after 15 seconds.", o.body);
            }
            accepter.join(1_000);
        }
    }

    // runs on the test thread what the app runs on the main thread
    private final LinkedBlockingQueue<Runnable> mainThread = new LinkedBlockingQueue<>();
    private final List<String> logs = Collections.synchronizedList(new ArrayList<>());
    private final ShapesRequest requests = new ShapesRequest(mainThread::add, logs::add);

    private static final class Screen implements ShapesRequest.Receiver {
        final List<String> shown = new ArrayList<>();

        @Override
        public void showLoading(boolean hello, String path) {
            shown.add("loading " + path);
        }

        @Override
        public void showResult(String path, Outcome outcome) {
            shown.add(outcome.pill + " " + outcome.title);
        }
    }

    // answers every connection with a circle, and counts them
    private static final class Server implements AutoCloseable {
        final ServerSocket socket = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        final AtomicInteger count = new AtomicInteger();

        Server() throws IOException {
            Thread thread = new Thread(() -> {
                while (true) {
                    try (Socket s = socket.accept()) {
                        count.incrementAndGet();
                        BufferedReader reader = new BufferedReader(
                                new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                        String line;
                        while ((line = reader.readLine()) != null && !line.isEmpty()) {
                            // request headers
                        }
                        String body = "{\"shape\":\"Circle\",\"status\":\"Circle (api key protected)\"}";
                        s.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n"
                                + "Content-Length: " + body.length() + "\r\nConnection: close\r\n\r\n" + body)
                                .getBytes(StandardCharsets.UTF_8));
                    } catch (IOException e) {
                        break;
                    }
                }
            });
            thread.setDaemon(true);
            thread.start();
        }

        Request request() {
            return new Request.Builder().url("http://127.0.0.1:" + socket.getLocalPort() + "/v1/shapes").build();
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }

    private void runResult() throws InterruptedException {
        Runnable r = mainThread.poll(5, TimeUnit.SECONDS);
        assertNotNull("no result within 5 seconds", r);
        r.run();
    }

    @Test
    public void oneRequestAtATime() throws Exception {
        try (Server server = new Server()) {
            Screen screen = new Screen();
            requests.attach(screen);
            requests.start(new OkHttpClient(), server.request(), false);
            requests.start(new OkHttpClient(), server.request(), false);
            assertTrue(requests.isBusy());
            runResult();
            assertFalse(requests.isBusy());
            assertEquals(Arrays.asList("loading /v1/shapes", "200 Circle"), screen.shown);
            assertEquals(1, server.count.get());
            assertEquals(Collections.singletonList("Shapes GET /v1/shapes 200 - -"), logs);
        }
    }

    // A dark mode switch while the request is in flight: the new activity shows the loading state, then the result.
    @Test
    public void resultReachesTheNewActivity() throws Exception {
        try (Server server = new Server()) {
            Screen old = new Screen();
            requests.attach(old);
            requests.start(new OkHttpClient(), server.request(), false);
            requests.detach(old);
            Screen recreated = new Screen();
            requests.attach(recreated);
            assertTrue(requests.isBusy());
            runResult();
            assertEquals(Collections.singletonList("loading /v1/shapes"), old.shown);
            assertEquals(Arrays.asList("loading /v1/shapes", "200 Circle"), recreated.shown);
        }
    }

    // The result comes back between onDestroy of the old activity and onCreate of the new one.
    @Test
    public void resultWaitsForTheNewActivity() throws Exception {
        try (Server server = new Server()) {
            Screen old = new Screen();
            requests.attach(old);
            requests.start(new OkHttpClient(), server.request(), false);
            requests.detach(old);
            runResult();
            assertFalse(requests.isBusy());
            Screen recreated = new Screen();
            requests.attach(recreated);
            assertEquals(Collections.singletonList("200 Circle"), recreated.shown);
            Screen later = new Screen();
            requests.attach(later);
            assertTrue(later.shown.isEmpty());
        }
    }
}
