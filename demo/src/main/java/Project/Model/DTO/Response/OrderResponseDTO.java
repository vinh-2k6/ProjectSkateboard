package Project.Model.DTO.Response;

import java.time.Instant;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderResponseDTO {
    private int id;

    private int totalPrice;

    private String status;

    private String paymentMethod;
    
    private Instant createdAt;

    private Instant expiresAt;

    private Instant shippedAt;

    private String receiverName;

    private String receiverPhone;

    private String shippingAddress;

    private List<OrderItemResponseDTO> orderItems;
}
