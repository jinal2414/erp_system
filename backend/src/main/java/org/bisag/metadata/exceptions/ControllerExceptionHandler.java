package org.bisag.metadata.exceptions;

import java.util.Date;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import com.fasterxml.jackson.databind.ObjectMapper;

@ControllerAdvice
public class ControllerExceptionHandler {
    public static final ObjectMapper mapper = new ObjectMapper();

    static {
        mapper.findAndRegisterModules();
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorMessage> messageNotReadableException(
            HttpMessageNotReadableException ex, WebRequest request) {

        // Check if response is already committed (prevents appending error to
        // successful response)
        if (request instanceof org.springframework.web.context.request.ServletWebRequest) {
            org.springframework.web.context.request.ServletWebRequest servletRequest = (org.springframework.web.context.request.ServletWebRequest) request;
            jakarta.servlet.http.HttpServletResponse response = servletRequest.getResponse();
            if (response != null && response.isCommitted()) {
                // Response already committed, don't write error (likely a successful response
                // was already sent)
                // This is expected behavior for retries, health checks, or async operations
                // Silently ignore to prevent duplicate response errors
                return null;
            }
        }

        // Suppress stack trace for missing request body errors (common from health
        // checks, etc.)
        String errorMessage = ex.getMessage();
        if (errorMessage != null && errorMessage.contains("Required request body is missing")) {
            // Don't print stack trace for this common, expected error
            ErrorMessage message = new ErrorMessage(HttpStatus.BAD_REQUEST.value(), new Date(),
                    "Request body is required", request.getDescription(false));
            return new ResponseEntity<ErrorMessage>(message, HttpStatus.BAD_REQUEST);
        }
        // For other read errors, log the full exception
        ex.printStackTrace();
        ErrorMessage message = new ErrorMessage(HttpStatus.BAD_REQUEST.value(), new Date(),
                "Could not read request body", request.getDescription(false));
        return new ResponseEntity<ErrorMessage>(message, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorMessage> methodArgInvalid(MethodArgumentNotValidException ex,
            WebRequest request) {
        ErrorMessage message = new ErrorMessage(HttpStatus.BAD_REQUEST.value(), new Date(),
                ex.getFieldErrors().get(0).getDefaultMessage(), request.getDescription(false));
        return new ResponseEntity<ErrorMessage>(message, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<?> badRequestException(BadRequestException ex, WebRequest request) {
        ErrorMessage message = new ErrorMessage(HttpStatus.BAD_REQUEST.value(), new Date(),
                ex.getMessage(), request.getDescription(false));
        return new ResponseEntity<ErrorMessage>(message, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<?> unauthorizedException(UnauthorizedException ex, WebRequest request) {
        ErrorMessage message = new ErrorMessage(HttpStatus.UNAUTHORIZED.value(), new Date(),
                ex.getMessage(), request.getDescription(false));
        return new ResponseEntity<ErrorMessage>(message, HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<?> forbiddenException(ForbiddenException ex, WebRequest request) {
        ErrorMessage message = new ErrorMessage(HttpStatus.FORBIDDEN.value(), new Date(),
                ex.getMessage(), request.getDescription(false));
        return new ResponseEntity<ErrorMessage>(message, HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<?> notFoundException(NotFoundException ex, WebRequest request) {
        ErrorMessage message = new ErrorMessage(HttpStatus.NOT_FOUND.value(), new Date(),
                ex.getMessage(), request.getDescription(false));
        return new ResponseEntity<ErrorMessage>(message, HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<?> maxUploadSizeExceeded(MaxUploadSizeExceededException ex,
            WebRequest request) {
        // Each audio chunk must be \u2264 5 MB. Check
        // spring.servlet.multipart.max-file-size
        ErrorMessage message = new ErrorMessage(
                HttpStatus.PAYLOAD_TOO_LARGE.value(), new Date(),
                "Chunk too large: max allowed per upload is 10 MB. Reduce CHUNK_SIZE on the frontend.",
                request.getDescription(false));
        return new ResponseEntity<ErrorMessage>(message, HttpStatus.PAYLOAD_TOO_LARGE);
    }

    @ExceptionHandler({
            org.springframework.web.context.request.async.AsyncRequestNotUsableException.class,
            org.apache.catalina.connector.ClientAbortException.class
    })
    public ResponseEntity<?> handleClientAbortException(Exception ex) {
        // Client connection was aborted or closed before response finished writing
        // (e.g. user refreshed the page, closed the tab, or cancelled an in-flight
        // request).
        // The socket is already closed, so do not attempt to write an error response or
        // log full stack traces.
        return null;
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> globalExceptionHandler(Exception ex, WebRequest request)
            throws BadRequestException {
        // Suppress logging if the cause is a client abort or broken socket pipe
        String msg = ex.getMessage();
        Throwable cause = ex.getCause();
        if (ex instanceof org.springframework.web.context.request.async.AsyncRequestNotUsableException
                || (msg != null && (msg.contains("aborted by the software") || msg.contains("Broken pipe")))
                || (cause != null && cause.getMessage() != null
                        && (cause.getMessage().contains("aborted by the software")
                                || cause.getMessage().contains("Broken pipe")))) {
            return null;
        }

        System.err.println("--- Caught error in global exception handler ---");
        ex.printStackTrace();
        System.err.println("--- x ---");
        ErrorMessage message = new ErrorMessage(HttpStatus.INTERNAL_SERVER_ERROR.value(), new Date(),
                "Internal Server Error", request.getDescription(false));
        return new ResponseEntity<ErrorMessage>(message, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
