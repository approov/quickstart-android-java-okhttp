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

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * The one request in flight. It lives outside the activity, so a dark mode switch or a rotation neither loses the
 * result nor lets a second request start. Use it on the main thread only.
 */
public final class ShapesRequest {

    /** The activity showing the requests. */
    public interface Receiver {
        void showLoading(boolean hello, String path);

        void showResult(String path, Outcome outcome);
    }

    /** Runs the result on the main thread. */
    interface Poster {
        void post(Runnable r);
    }

    /** Writes the log line. */
    interface Logger {
        void log(String line);
    }

    private static final class Loading {
        final boolean hello;
        final String path;

        Loading(boolean hello, String path) {
            this.hello = hello;
            this.path = path;
        }
    }

    private static ShapesRequest shared;

    /** The app's only instance, created on first use. */
    public static ShapesRequest shared() {
        if (shared == null) {
            Handler main = new Handler(Looper.getMainLooper());
            shared = new ShapesRequest(main::post, line -> Log.i("Shapes", line));
        }
        return shared;
    }

    private final Poster post;
    private final Logger log;

    private Loading loading;
    private Receiver receiver;
    // a result that came back while no activity was attached
    private String unreadPath;
    private Outcome unread;

    ShapesRequest(Poster post, Logger log) {
        this.post = post;
        this.log = log;
    }

    /** True while a request is in flight. */
    public boolean isBusy() {
        return loading != null;
    }

    /** Shows the request in flight, or a result that came back while the activity was being recreated. */
    public void attach(Receiver r) {
        receiver = r;
        if (loading != null) r.showLoading(loading.hello, loading.path);
        if (unread != null) {
            Outcome outcome = unread;
            unread = null;
            r.showResult(unreadPath, outcome);
        }
    }

    public void detach(Receiver r) {
        if (receiver == r) receiver = null;
    }

    /** Sends the request with a 15 second timeout, unless a request is already in flight. It never retries. */
    public void start(OkHttpClient client, Request request, final boolean hello) {
        if (isBusy()) return;
        final String path = Outcome.pathOf(request.url().toString());
        loading = new Loading(hello, path);
        if (receiver != null) receiver.showLoading(hello, path);
        withTimeout(client).newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                finish(path, Outcome.fromFailure(e));
            }

            @Override
            public void onResponse(Call call, Response response) {
                Outcome outcome;
                try {
                    ResponseBody body = response.body();
                    outcome = Outcome.fromResponse(hello, response.code(), body != null ? body.string() : null,
                            response.header("X-Request-ID"));
                } catch (IOException e) {
                    outcome = Outcome.fromFailure(e);
                } finally {
                    response.close();
                }
                finish(path, outcome);
            }
        });
    }

    private void finish(final String path, final Outcome outcome) {
        log.log(outcome.logLine(path));
        post.post(() -> {
            loading = null;
            if (receiver != null) {
                receiver.showResult(path, outcome);
            } else {
                unreadPath = path;
                unread = outcome;
            }
        });
    }

    /**
     * Returns the client with 15 seconds for connecting, reading, writing and the whole call. OkHttp's own connect,
     * read and write timeouts are 10 seconds, so without this a stalled server would time out after 10 seconds, not
     * 15. newBuilder keeps the client's interceptors and pinner, so the client from ApproovService still adds the
     * Approov token and pins the connection.
     */
    public static OkHttpClient withTimeout(OkHttpClient client) {
        return withTimeout(client, Outcome.TIMEOUT_SECONDS);
    }

    static OkHttpClient withTimeout(OkHttpClient client, long seconds) {
        return client.newBuilder()
                .connectTimeout(seconds, TimeUnit.SECONDS)
                .readTimeout(seconds, TimeUnit.SECONDS)
                .writeTimeout(seconds, TimeUnit.SECONDS)
                .callTimeout(seconds, TimeUnit.SECONDS)
                .build();
    }
}
