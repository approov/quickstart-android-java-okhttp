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

/**
 * The checks a request to the shapes URL faces or passed. The level comes from the URL path, so changing the URL in
 * strings.xml, as the tutorial does, updates the meter. The sentence is null for a path that is not v1, v3 or v5.
 */
public final class Protection {
    public final boolean apiKey;
    public final boolean approov;
    public final boolean signature;
    public final String sentence;

    Protection(boolean apiKey, boolean approov, boolean signature, String sentence) {
        this.apiKey = apiKey;
        this.approov = approov;
        this.signature = signature;
        this.sentence = sentence;
    }

    /** False for a path that is not v1, v3 or v5: the meter then shows only the path. */
    public boolean isKnown() {
        return sentence != null;
    }

    /** The one label screen readers hear, for example "Protection: API key on, Approov on, Signature off". */
    public String accessibilityLabel() {
        return "Protection: API key " + onOff(apiKey) + ", Approov " + onOff(approov) + ", Signature " + onOff(signature);
    }

    /**
     * The level for a path (without a trailing slash). installSignature is message_signature.install from the last
     * shape response: v5 shows a signature only after the API said it checked a valid one.
     */
    public static Protection of(String path, String installSignature) {
        switch (path) {
            case "/v1/shapes":
                return new Protection(true, false, false, "API key only. Anyone who copies the key can call the API.");
            case "/v3/shapes":
                return new Protection(true, true, false, "Only the genuine app on a safe device gets a shape.");
            case "/v5/shapes":
                if ("valid".equals(installSignature)) {
                    return new Protection(true, true, true, "Each request is also signed by this app install.");
                }
                if ("not_required".equals(installSignature)) {
                    return new Protection(true, true, false,
                            "Message signing is off for this app, so its requests are not signed.");
                }
                return new Protection(true, true, false,
                        "The API also checks request signatures when message signing is on.");
            default:
                return new Protection(false, false, false, null);
        }
    }

    private static String onOff(boolean on) {
        return on ? "on" : "off";
    }
}
