package com.artisyn.tournamentiq.shared.api;

import com.artisyn.tournamentiq.match.domain.InvalidMatchException;
import com.artisyn.tournamentiq.schedule.domain.ScheduleFailureException;
import com.artisyn.tournamentiq.schedule.domain.ScheduleOutcome;
import com.artisyn.tournamentiq.schedule.domain.ScheduleStateConflictException;
import com.artisyn.tournamentiq.schedule.domain.ValidationViolation;
import com.artisyn.tournamentiq.schedule.api.GeneratedScheduleController;
import com.artisyn.tournamentiq.shared.application.ResourceNotFoundException;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonMappingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.time.Instant;

@RestControllerAdvice
class ApiErrors extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    ProblemDetail notFound(ResourceNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "TOURNAMENT_NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(InvalidMatchException.class)
    ProblemDetail invalidMatch(InvalidMatchException exception) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", exception.getMessage());
        problem.setProperty("errors", List.of(new FieldViolation(exception.field(), exception.getMessage())));
        return problem;
    }

    @ExceptionHandler(ScheduleStateConflictException.class)
    ProblemDetail scheduleConflict(ScheduleStateConflictException exception) {
        ProblemDetail problem = problem(
                HttpStatus.CONFLICT, ScheduleOutcome.SCHEDULE_STATE_CONFLICT.name(), exception.getMessage());
        problem.setProperty("reason", exception.reason().name());
        return problem;
    }

    @ExceptionHandler(ScheduleFailureException.class)
    ProblemDetail scheduleFailure(ScheduleFailureException exception, ServletWebRequest request) {
        HttpStatus status = switch (exception.code()) {
            case INVALID_CONFIGURATION, SCHEDULE_INVALID -> HttpStatus.BAD_REQUEST;
            case INSUFFICIENT_THEORETICAL_CAPACITY, PROVEN_INFEASIBLE, SEARCH_LIMIT_EXHAUSTED ->
                    HttpStatus.UNPROCESSABLE_ENTITY;
            case SCHEDULE_STATE_CONFLICT -> HttpStatus.CONFLICT;
            case INTERNAL_FAILURE -> HttpStatus.INTERNAL_SERVER_ERROR;
            case SUCCESS -> throw new IllegalStateException("SUCCESS cannot be mapped as a failure.");
        };
        String detail = exception.getMessage();
        if (exception.code() == ScheduleOutcome.INTERNAL_FAILURE) {
            boolean save = "/api/tournaments/{tournamentId}/schedule".equals(
                    request.getRequest().getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
            detail = save ? "Schedule persistence failed. Try again." : "Schedule generation failed. Try again.";
        }
        ProblemDetail problem = problem(status, exception.code().name(), detail);
        if (exception.code() == ScheduleOutcome.INVALID_CONFIGURATION) {
            problem.setProperty("errors", List.of(new FieldViolation("configuration", exception.getMessage())));
        }
        if (exception.code() == ScheduleOutcome.SCHEDULE_INVALID && !exception.violations().isEmpty()) {
            problem.setProperty("violations", exception.violations().stream().map(ApiViolation::from).toList());
        }
        return problem;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        boolean scheduling = GeneratedScheduleController.class.isAssignableFrom(
                exception.getParameter().getContainingClass());
        ProblemDetail problem = problem(
                HttpStatus.BAD_REQUEST,
                scheduling ? ScheduleOutcome.INVALID_CONFIGURATION.name() : "VALIDATION_FAILED",
                "Check the highlighted fields.");
        List<FieldViolation> violations = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldViolation(error.getField(), error.getDefaultMessage()))
                .toList();
        if (scheduling) {
            violations = violations.stream().sorted(Comparator.comparing(FieldViolation::field)
                    .thenComparing(FieldViolation::message)).toList();
        }
        problem.setProperty("errors", violations);
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "The request body is missing or invalid.");
        if (isScheduling(request)) {
            String field = "configuration";
            if (exception.getCause() instanceof JsonMappingException mapping) {
                String path = mapping.getPath().stream().map(JsonMappingException.Reference::getFieldName)
                        .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.joining("."));
                if (!path.isEmpty()) field = path;
            }
            problem = problem(HttpStatus.BAD_REQUEST, ScheduleOutcome.INVALID_CONFIGURATION.name(),
                    "The scheduling request body is missing or invalid.");
            problem.setProperty("errors", List.of(new FieldViolation(field, "Provide a valid value.")));
        }
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (body instanceof ProblemDetail problem
                && (problem.getProperties() == null || !problem.getProperties().containsKey("code"))) {
            problem.setProperty("code", "HTTP_" + status.value());
        }
        return super.createResponseEntity(body, headers, status, request);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception exception, ServletWebRequest request) {
        log.error("Unexpected REST failure", exception);
        if (isScheduling(request)) {
            return scheduleFailure(ScheduleFailureException.of(ScheduleOutcome.INTERNAL_FAILURE,
                    "Unexpected scheduling failure."), request);
        }
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected error occurred.");
    }

    private boolean isScheduling(WebRequest request) {
        Object handler = request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE,
                RequestAttributes.SCOPE_REQUEST);
        return handler instanceof HandlerMethod method
                && GeneratedScheduleController.class.isAssignableFrom(method.getBeanType());
    }

    private ProblemDetail problem(HttpStatus status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return problem;
    }

    record FieldViolation(String field, String message) {}

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    record ApiViolation(
            String code,
            String path,
            String fixtureKey,
            String relatedFixtureKey,
            UUID teamId,
            UUID fieldId,
            Instant startsAt,
            Instant endsAt,
            Map<String, Object> parameters
    ) {
        static ApiViolation from(ValidationViolation violation) {
            return new ApiViolation(
                    violation.code().name(), violation.path(), violation.fixtureKey(),
                    violation.relatedFixtureKey(), violation.teamId(), violation.fieldId(),
                    violation.startsAt(), violation.endsAt(), violation.parameters());
        }
    }
}
