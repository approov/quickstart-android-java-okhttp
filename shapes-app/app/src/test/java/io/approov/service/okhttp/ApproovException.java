package io.approov.service.okhttp;

import java.io.IOException;

/** Stand-in with the name of the service layer class, so the tests run before the service layer is added. */
public class ApproovException extends IOException {
    public ApproovException(String message) {
        super(message);
    }
}
