package Project.Model.DTO.Request;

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
public class CreateOrderItemDTO {
    private List<OrderItemRequestDTO> items;
    private String paymentMethod;
    private String receiverName;
    private String receiverPhone;
    private String shippingAddress;
}
