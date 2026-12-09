package io.approov.service.okhttp;

/** Stand-in with the name of the service layer class, so the tests run before the service layer is added. */
public class ApproovNetworkException extends ApproovException {
    public ApproovNetworkException(String message) {
        super(message);
    }
}
