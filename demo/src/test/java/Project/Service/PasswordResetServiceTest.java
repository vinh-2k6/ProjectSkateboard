package Project.Service;

import Project.Exception.ResourceNotFoundException;
import Project.Exception.UsedResetTokenException;
import Project.Model.Entity.PasswordResetToken;
import Project.Model.Entity.User;
import Project.Repository.PasswordResetTokenRepository;
import Project.Repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordResetTokenRepository tokenRepository;
    @Mock
    private EmailService emailService;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private PasswordResetService passwordResetService;

    private User user;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(passwordResetService, "frontendUrl", "http://localhost:5173");
        user = new User();
        user.setId(1);
        user.setEmail("user@gmail.com");
        user.setPassword("old-pass");
    }

    private String sha256Hex(String raw) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void forgotPassword_shouldDoNothingWhenEmailDoesNotExist() {
        when(userRepository.findByEmail("missing@gmail.com")).thenReturn(null);

        passwordResetService.forgotPassword("missing@gmail.com");

        verify(tokenRepository, never()).save(any());
        verify(emailService, never()).sendResetPasswordEmail(anyString(), anyString());
    }

    @Test
    void forgotPassword_shouldDeleteOldTokenSaveHashedTokenAndSendEmail() {
        when(userRepository.findByEmail("user@gmail.com")).thenReturn(user);

        passwordResetService.forgotPassword("user@gmail.com");

        verify(tokenRepository).deleteByUser(user);
        ArgumentCaptor<PasswordResetToken> captor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(captor.capture());

        PasswordResetToken saved = captor.getValue();
        assertEquals(user, saved.getUser());
        assertFalse(saved.isUsed());
        assertNotNull(saved.getTokenHash());
        assertEquals(64, saved.getTokenHash().length());
        assertTrue(saved.getExpiresAt().isAfter(Instant.now()));

        verify(emailService).sendResetPasswordEmail(
                eq("user@gmail.com"),
                argThat(link -> link.startsWith("http://localhost:5173/reset-password?token="))
        );
    }

    @Test
    void resetPassword_shouldUpdatePasswordAndMarkTokenUsed() throws Exception {
        String rawToken = "my-raw-token";
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(sha256Hex(rawToken));
        resetToken.setUsed(false);
        resetToken.setExpiresAt(Instant.now().plus(10, ChronoUnit.MINUTES));

        when(tokenRepository.findByTokenHash(sha256Hex(rawToken))).thenReturn(Optional.of(resetToken));
        when(passwordEncoder.encode("newPassword123")).thenReturn("encoded-new");

        passwordResetService.resetPassword(rawToken, "newPassword123");

        assertEquals("encoded-new", user.getPassword());
        assertTrue(resetToken.isUsed());
        verify(userRepository).save(user);
        verify(tokenRepository).save(resetToken);
    }

    @Test
    void resetPassword_shouldThrowWhenTokenNotFound() {
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> passwordResetService.resetPassword("bad-token", "newPassword123"));
    }

    @Test
    void resetPassword_shouldThrowWhenTokenAlreadyUsed() throws Exception {
        String rawToken = "used-token";
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUsed(true);
        resetToken.setExpiresAt(Instant.now().plus(10, ChronoUnit.MINUTES));

        when(tokenRepository.findByTokenHash(sha256Hex(rawToken))).thenReturn(Optional.of(resetToken));

        assertThrows(UsedResetTokenException.class,
                () -> passwordResetService.resetPassword(rawToken, "newPassword123"));
    }

    @Test
    void resetPassword_shouldThrowWhenTokenExpired() throws Exception {
        String rawToken = "expired-token";
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUsed(false);
        resetToken.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));

        when(tokenRepository.findByTokenHash(sha256Hex(rawToken))).thenReturn(Optional.of(resetToken));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> passwordResetService.resetPassword(rawToken, "newPassword123"));
        assertEquals("Token expired", ex.getMessage());
    }
}
