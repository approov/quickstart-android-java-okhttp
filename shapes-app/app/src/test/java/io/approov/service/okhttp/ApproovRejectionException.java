package io.approov.service.okhttp;

/** Stand-in with the name of the service layer class, so the tests run before the service layer is added. */
public class ApproovRejectionException extends ApproovException {
    private final String arc;
    private final String rejectionReasons;

    public ApproovRejectionException(String message, String arc, String rejectionReasons) {
        super(message);
        this.arc = arc;
        this.rejectionReasons = rejectionReasons;
    }

    public String getARC() {
        return arc;
    }

    public String getRejectionReasons() {
        return rejectionReasons;
    }
}
