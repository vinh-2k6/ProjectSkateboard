package Project.Exception;

public class UsedResetTokenException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public UsedResetTokenException(String message) {
        super(message);
    }
}
