package Project.Model.Validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import Project.Model.DTO.Request.ResetPasswordRequest;
import Project.Model.DTO.Request.UserRequestDTO;
import Project.Model.Entity.User;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UserValidationTest {

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void validateUser_shouldPassWhenNameAndEmailAreValid() {
        // Arrange
        User user = new User();
        user.setName("Nguyen Van A");
        user.setEmail("user@gmail.com");

        // Act
        var violations = validator.validate(user);

        // Assert
        assertThat(violations).isEmpty();
    }

    @Test
    void validateUser_shouldReturnViolationsWhenNameAndEmailAreBlank() {
        // Arrange
        User user = new User();
        user.setName("");
        user.setEmail(" ");

        // Act
        var violations = validator.validate(user);

        // Assert
        assertThat(violations).hasSize(2);

        assertThat(violations)
                .extracting(v -> v.getMessage())
                .containsExactlyInAnyOrder(
                        "name không được để trống",
                        "email không được để trống"
                );
    }

    @Test
    void validateUser_shouldAllowNullOptionalFields() {
        // Arrange
        User user = new User();
        user.setName("Nguyen Van A");
        user.setEmail("user@gmail.com");

        user.setPassword(null);
        user.setPhone(null);
        user.setAddress(null);
        user.setGoogleId(null);

        // Act
        var violations = validator.validate(user);

        // Assert
        assertThat(violations).isEmpty();
    }

    @Test
    void validateUserRequestDTO_shouldPassWithStrongPassword() {
        UserRequestDTO dto = new UserRequestDTO(
                "Nguyen Van A", "user@gmail.com", "Strong@123", "0912345678", "Hanoi");

        assertThat(validator.validate(dto)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ab1!", "lowercase@1", "NoSpecial1", "NoDigit@abc", "Has Space@1"})
    void validateUserRequestDTO_shouldRejectWeakPasswords(String weakPassword) {
        UserRequestDTO dto = new UserRequestDTO(
                "Nguyen Van A", "user@gmail.com", weakPassword, "0912345678", "Hanoi");

        var violations = validator.validate(dto);
        assertThat(violations).isNotEmpty();
    }

    @Test
    void validateResetPasswordRequest_shouldRejectWeakAndAcceptStrong() {
        assertThat(validator.validate(new ResetPasswordRequest("tok", "weakpass1"))).isNotEmpty();
        assertThat(validator.validate(new ResetPasswordRequest("tok", "Strong@123"))).isEmpty();
    }
}
