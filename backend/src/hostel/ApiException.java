package hostel;

/** An error that should be reported to the client with a specific HTTP status. */
final class ApiException extends RuntimeException {
    final int status;
    ApiException(int status, String message) { super(message); this.status = status; }
    static ApiException badRequest(String m) { return new ApiException(400, m); }
    static ApiException notFound(String m) { return new ApiException(404, m); }
    static ApiException conflict(String m) { return new ApiException(409, m); }
}
