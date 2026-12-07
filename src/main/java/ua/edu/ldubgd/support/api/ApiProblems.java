package ua.edu.ldubgd.support.api;

import java.util.List;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import ua.edu.ldubgd.support.service.SupportException;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = {RequestApi.class, CatalogApi.class})
public class ApiProblems extends ResponseEntityExceptionHandler {
    @ExceptionHandler(SupportException.class)
    ProblemDetail applicationProblem(SupportException error) {
        return ProblemDetail.forStatusAndDetail(error.getStatus(), error.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail accessDenied() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Ця дія недоступна для вашої ролі.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integrityProblem() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Зміна конфліктує з наявними даними. Оновіть дані й спробуйте ще раз.");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException error,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Перевірте значення полів.");
        List<FieldProblem> fields = error.getFieldErrors().stream()
                .map(field -> new FieldProblem(field.getField(), field.getDefaultMessage()))
                .toList();
        problem.setProperty("errors", fields);
        return handleExceptionInternal(error, problem, headers, status, request);
    }

    record FieldProblem(String field, String message) {}
}
