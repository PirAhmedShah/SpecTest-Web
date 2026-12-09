package com.spectest.web.presentation;

import com.spectest.web.service.NotFoundException;
import com.spectest.web.service.ResourceAccessException;
import com.spectest.web.service.SpecTestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(NotFoundException ex, Model model) {
        model.addAttribute("statusCode", 404);
        model.addAttribute("errorTitle", "Resource Not Found");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error";
    }

    @ExceptionHandler({ResourceAccessException.class, AccessDeniedException.class})
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String handleForbidden(Exception ex, Model model) {
        model.addAttribute("statusCode", 403);
        model.addAttribute("errorTitle", "Access Denied");
        model.addAttribute("errorMessage", "You do not have permission to perform this action.");
        return "error";
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public String handleMaxUpload(MaxUploadSizeExceededException ex, Model model) {
        model.addAttribute("statusCode", 413);
        model.addAttribute("errorTitle", "Upload Too Large");
        model.addAttribute("errorMessage", "Uploaded ZIP exceeds the maximum allowed size of 25 MB.");
        return "error";
    }

    @ExceptionHandler(SpecTestException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handleSpecTestException(SpecTestException ex, Model model) {
        log.warn("Handled domain error code={}: {}", ex.getErrorCode(), ex.getMessage());
        model.addAttribute("statusCode", 400);
        model.addAttribute("errorTitle", "Request Error");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error";
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public String handleUnexpected(Exception ex, Model model) {
        log.error("Unhandled unexpected exception type={}", ex.getClass().getSimpleName());
        model.addAttribute("statusCode", 500);
        model.addAttribute("errorTitle", "Unexpected Error");
        model.addAttribute("errorMessage", "An unexpected error occurred. Please try again.");
        return "error";
    }
}
