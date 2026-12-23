package br.remoto.web.api;

import br.remoto.storage.StaleWriteException;
import br.remoto.web.i18n.Messages;
import br.remoto.web.sim.InvalidScenarioException;
import br.remoto.web.sim.QuotaExceededException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.NoSuchElementException;

/**
 * Errors of the API as RFC 9457 problems (application/problem+json).
 *
 * <p>An invalid scenario answers 422 with the list of what is wrong in {@code errors}, as the
 * OpenAPI description of the endpoints says (until 04/12/2026 it answered 400, with the list under
 * the Portuguese key {@code erros}, in an API that is otherwise in English).
 */
@RestControllerAdvice(basePackageClasses = ApiExceptionHandler.class)
class ApiExceptionHandler {

    @ExceptionHandler(InvalidScenarioException.class)
    ProblemDetail invalid(InvalidScenarioException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT,
                Messages.msg("scenario.invalid.title"));
        problem.setProperty("errors", e.errors());
        return problem;
    }

    @ExceptionHandler(NoSuchElementException.class)
    ProblemDetail notFound(NoSuchElementException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** A public scenario that left (issue #195) or was renamed (issue #193): gone, and not unknown, with what to use now. */
    @ExceptionHandler(FormerScenarioException.class)
    ProblemDetail former(FormerScenarioException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.GONE, e.getMessage());
        problem.setProperty("reason", e.former().reason());
        problem.setProperty("use", e.former().use());
        problem.setProperty("lastRelease", e.former().lastRelease());
        return problem;
    }

    @ExceptionHandler(StaleWriteException.class)
    ProblemDetail stale(StaleWriteException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.PRECONDITION_FAILED, e.getMessage());
    }

    @ExceptionHandler(QuotaExceededException.class)
    ProblemDetail quota(QuotaExceededException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, e.getMessage());
    }

    /** A file over the upload limit: the same 413 and message the pages give. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail tooLarge(MaxUploadSizeExceededException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, Messages.msg("upload.tooLarge"));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badRequest(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
