package Project.Model.DTO.Request;

import Project.Helper.PasswordPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor

public class ResetPasswordRequest {

    @NotBlank(message = "Token không được để trống")
    private String token;

    @NotBlank(message = "Password không được để trống")
    @Pattern(regexp = PasswordPolicy.STRONG_PASSWORD_REGEX, message = PasswordPolicy.STRONG_PASSWORD_MESSAGE)
    private String newPassword;

}