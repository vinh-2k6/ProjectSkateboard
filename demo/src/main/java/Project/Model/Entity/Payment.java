
package Project.Model.Entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // Payment thuộc về Order nào
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    // Mã giao dịch riêng cho mỗi lần thanh toán
    @Column(name = "transaction_ref", nullable = false, unique = true, length = 100)
    private String transactionRef;

    // Số tiền thanh toán (VND)
    @Column(nullable = false)
    private Long amount;

    // Phương thức thanh toán: VNPAY
    @Column(name = "payment_method", nullable = false)
    private String paymentMethod;

    // PENDING, SUCCESS, FAILED
    @Column(nullable = false)
    private String status;

    // Mã giao dịch do VNPay trả về
    @Column(name = "vnp_transaction_no")
    private String vnpTransactionNo;

    // Mã phản hồi từ VNPay, ví dụ 00, 24...
    @Column(name = "vnp_response_code")
    private String vnpResponseCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
