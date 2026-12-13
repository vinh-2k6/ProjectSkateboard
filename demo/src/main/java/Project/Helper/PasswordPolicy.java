package Project.Helper;

public final class PasswordPolicy {

    private PasswordPolicy() {
    }

    /**
     * Tối thiểu 8 ký tự (tối đa 100), có ít nhất 1 chữ viết hoa, 1 chữ số,
     * 1 ký tự đặc biệt và không chứa khoảng trắng.
     */
    public static final String STRONG_PASSWORD_REGEX =
            "^(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9\\s])\\S{8,100}$";

    public static final String STRONG_PASSWORD_MESSAGE =
            "Mật khẩu phải từ 8 đến 100 ký tự, gồm ít nhất 1 chữ hoa, 1 chữ số và 1 ký tự đặc biệt (không chứa khoảng trắng)";
}
