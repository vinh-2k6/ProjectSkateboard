package Project.Service;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    public void sendResetPasswordEmail(String toEmail, String resetLink) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setTo(toEmail);
        message.setSubject("Reset Your Password");

        message.setText(
            "We received a request to reset your password.\n\n"
            + "Click the link below:\n"
            + resetLink + "\n\n"
            + "This link expires in 15 minutes."
        );

        mailSender.send(message);
    }
}

