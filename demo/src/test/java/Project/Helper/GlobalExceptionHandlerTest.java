package Project.Helper;

import Project.Exception.ResourceAlreadyExistsException;
import Project.Exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleNotFound_shouldReturnBadRequestWithMessage() {
        ResponseEntity<?> res = handler.handleNotFound(new ResourceNotFoundException("Not found"));

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        ApiResponse<?> body = assertInstanceOf(ApiResponse.class, res.getBody());
        assertEquals("Not found", body.getMessage());
    }

    @Test
    void handleAlreadyExists_shouldReturnBadRequestWithMessage() {
        ResponseEntity<?> res = handler.handleNotFound(new ResourceAlreadyExistsException("Already exists"));

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        ApiResponse<?> body = assertInstanceOf(ApiResponse.class, res.getBody());
        assertEquals("Already exists", body.getMessage());
    }

    @Test
    void handleAuthenticationException_shouldReturnUnauthorized() {
        ResponseEntity<?> res = handler.handleAuthenticationException(new BadCredentialsException("bad"));

        assertEquals(HttpStatus.UNAUTHORIZED, res.getStatusCode());
        ApiResponse<?> body = assertInstanceOf(ApiResponse.class, res.getBody());
        assertEquals("Tên tài khoản hoặc mật khẩu không chính xác", body.getMessage());
    }

    @Test
    void handleValidationExceptions_shouldAggregateFieldErrors() throws Exception {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "target");
        bindingResult.addError(new FieldError("target", "name", "must not be blank"));
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(null, bindingResult);

        ResponseEntity<ApiResponse<Object>> res = handler.handleValidationExceptions(ex);

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals("VALIDATION_ERROR", res.getBody().getErrorCode());
        assertTrue(res.getBody().getMessage().contains("name: must not be blank"));
    }

    @Test
    void handleAllException_shouldReturnBadRequest() {
        ResponseEntity<?> res = handler.handleAllException(new RuntimeException("boom"));

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        ApiResponse<?> body = assertInstanceOf(ApiResponse.class, res.getBody());
        assertEquals("boom", body.getMessage());
    }
}
