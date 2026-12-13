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
public class UserRequestDTO {

	@NotBlank(message = "name không được để trống")
	private String name;

	@NotBlank(message = "email không được để trống")
    private String email;
    
    @NotBlank(message = "password không được để trống")
    @Pattern(regexp = PasswordPolicy.STRONG_PASSWORD_REGEX, message = PasswordPolicy.STRONG_PASSWORD_MESSAGE)
    private String password;

    @NotBlank(message = "phone không được để trống")
    private String phone;

    @NotBlank(message = "address không được để trống")
    private String address;

	//private Role role;
}
