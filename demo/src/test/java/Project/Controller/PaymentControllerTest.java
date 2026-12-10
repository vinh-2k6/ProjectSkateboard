package Project.Controller;

import Project.Config.SecurityConfig;
import Project.Exception.CustomAccessDeniedHandler;
import Project.Exception.CustomAuthenticationEntryPoint;
import Project.Model.DTO.Response.PaymentResponseDTO;
import Project.Service.PaymentService;
import Project.Service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = PaymentController.class,
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class
)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class})
@EnableWebSecurity
@TestPropertySource(properties = {
        "project.jwt.base64-secret=dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci10ZXN0aW5nLWp3dC1oczI1Ng==",
        "project.jwt.access-token-validity-in-seconds=3600",
        "project.jwt.refresh-token-validity-in-seconds=3600"
})
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private UserService userService;

    private String userToken() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .subject("user@gmail.com")
                .claim("id", 5)
                .claim("scope", "ROLE_USER")
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void createPayment_shouldReturnPaymentUrlForAuthenticatedUser() throws Exception {
        PaymentResponseDTO response = new PaymentResponseDTO(
                "https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_TxnRef=PSB123",
                "PSB123"
        );
        when(paymentService.createPayment(123, 5, "203.0.113.10")).thenReturn(response);

        mockMvc.perform(post("/api/v1/payment/vnpay/create/123")
                        .header("Authorization", "Bearer " + userToken())
                        .header("X-Forwarded-For", "203.0.113.10, 10.0.0.1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.paymentUrl").value("https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_TxnRef=PSB123"))
                .andExpect(jsonPath("$.data.transactionRef").value("PSB123"));

        verify(paymentService).createPayment(123, 5, "203.0.113.10");
    }

    @Test
    void createPayment_shouldNormalizeIpv6Localhost() throws Exception {
        PaymentResponseDTO response = new PaymentResponseDTO(
                "https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_TxnRef=PSB456",
                "PSB456"
        );
        when(paymentService.createPayment(123, 5, "127.0.0.1")).thenReturn(response);

        mockMvc.perform(post("/api/v1/payment/vnpay/create/123")
                        .header("Authorization", "Bearer " + userToken())
                        .with(request -> {
                            request.setRemoteAddr("0:0:0:0:0:0:0:1");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.transactionRef").value("PSB456"));

        verify(paymentService).createPayment(123, 5, "127.0.0.1");
    }

    @Test
    void createPayment_shouldReturn401WithoutToken() throws Exception {
        mockMvc.perform(post("/api/v1/payment/vnpay/create/123"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void handleVNPayReturn_shouldRedirectToFrontendWithoutAuth() throws Exception {
        String expectedRedirect = "http://localhost:5173/payment/result?status=SUCCESS&orderId=123&transactionRef=PSB123";
        when(paymentService.processPaymentReturn(anyMap())).thenReturn(expectedRedirect);

        mockMvc.perform(get("/api/v1/payment/vnpay/return")
                        .param("vnp_TxnRef", "PSB123")
                        .param("vnp_ResponseCode", "00")
                        .param("vnp_TransactionStatus", "00")
                        .param("vnp_SecureHash", "dummyhash"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", expectedRedirect));

        verify(paymentService).processPaymentReturn(Map.of(
                "vnp_TxnRef", "PSB123",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_SecureHash", "dummyhash"
        ));
    }

    @Test
    void handleVNPayIPN_shouldReturnRawRspCodeJsonWithoutAuth() throws Exception {
        when(paymentService.processPaymentIPN(anyMap())).thenReturn(Map.of(
                "RspCode", "00",
                "Message", "Confirm Success"
        ));

        mockMvc.perform(get("/api/v1/payment/vnpay/ipn")
                        .param("vnp_TxnRef", "PSB123")
                        .param("vnp_ResponseCode", "00")
                        .param("vnp_TransactionStatus", "00")
                        .param("vnp_SecureHash", "dummyhash"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode").value("00"))
                .andExpect(jsonPath("$.Message").value("Confirm Success"));

        verify(paymentService).processPaymentIPN(Map.of(
                "vnp_TxnRef", "PSB123",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_SecureHash", "dummyhash"
        ));
    }
}
