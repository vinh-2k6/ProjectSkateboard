package Project.Repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import Project.Model.Entity.Payment;
import jakarta.persistence.LockModeType;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Integer> {

    Optional<Payment> findByTransactionRef(String transactionRef);

    boolean existsByOrder_IdAndStatus(
            Integer orderId,
            String status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT p
        FROM Payment p
        WHERE p.transactionRef = :transactionRef
    """)
    Optional<Payment> findByTransactionRefForUpdate(
            @Param("transactionRef") String transactionRef
    );

    @Modifying
    @Query("""
        UPDATE Payment p
        SET p.status = :newStatus
        WHERE p.order.id = :orderId
        AND p.status = 'PENDING'
    """)
    int updatePendingPaymentsStatusByOrderId(
            @Param("orderId") Integer orderId,
            @Param("newStatus") String newStatus
    );
}
