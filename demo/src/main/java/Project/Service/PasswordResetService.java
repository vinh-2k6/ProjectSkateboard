package Project.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.beans.factory.annotation.Value;

import Project.Exception.ResourceAlreadyExistsException;
import Project.Exception.ResourceNotFoundException;
import Project.Exception.UsedResetTokenException;
import Project.Model.Entity.PasswordResetToken;
import Project.Model.Entity.User;
import Project.Repository.PasswordResetTokenRepository;
import Project.Repository.UserRepository;
import lombok.RequiredArgsConstructor;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    // Tạo bộ sinh số ngẫu nhiên an toàn
    private final SecureRandom secureRandom = new SecureRandom();

    // 1. Generate Reset Token
    private String generateResetToken() {

        byte[] randomBytes = new byte[64];

        secureRandom.nextBytes(randomBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
    }

    // 2. Hash Reset Token bằng SHA-256
    private String hashToken(String token) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    
    @Transactional
    public void forgotPassword(String email) {

        User user = userRepository.findByEmail(email);

        // Không tiết lộ email có tồn tại hay không
        if (user == null) {
            return;
        }

        // Xóa token cũ
        tokenRepository.deleteByUser(user);

        // Tạo token mới
        String rawToken = generateResetToken();

        // Hash token trước khi lưu
        String tokenHash = hashToken(rawToken);

        // Tạo entity
        PasswordResetToken resetToken = new PasswordResetToken();

        Instant now = Instant.now();

        resetToken.setUser(user);
        resetToken.setTokenHash(tokenHash);
        resetToken.setCreatedAt(now);
        resetToken.setExpiresAt(now.plus(15, ChronoUnit.MINUTES));
        resetToken.setUsed(false);

        tokenRepository.save(resetToken);

        // Tạo đường dẫn gửi qua email
        String resetLink = frontendUrl
                + "/reset-password?token="
                + URLEncoder.encode(
                        rawToken,
                        StandardCharsets.UTF_8
                );
        System.out.println("RESET LINK: " + resetLink);

        // Gửi email
        emailService.sendResetPasswordEmail(
                user.getEmail(),
                resetLink
        );
    }


    @Transactional
    public void resetPassword(String rawToken, String newPassword) {

        // Hash token nhận được từ frontend
        String tokenHash = hashToken(rawToken);

            // Tìm token trong database
            PasswordResetToken resetToken =
                    tokenRepository.findByTokenHash(tokenHash)
                        .orElseThrow(() ->
                            new ResourceNotFoundException("Invalid token")
                        );

            // Kiểm tra đã sử dụng chưa
            if (resetToken.isUsed()) {
                throw new UsedResetTokenException("Token already used");
            }

        // Kiểm tra hết hạn chưa
        if (resetToken.getExpiresAt()
                .isBefore(Instant.now())) {
            throw new RuntimeException("Token expired");
        }

        // Lấy User
        User user = resetToken.getUser();

        // Hash mật khẩu mới bằng BCrypt
        user.setPassword(
                passwordEncoder.encode(newPassword)
        );

        userRepository.save(user);

        // Đánh dấu token đã sử dụng
        resetToken.setUsed(true);

        tokenRepository.save(resetToken);
    }


}
