package Project.Repository;



import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import Project.Model.Entity.Order;
import jakarta.persistence.LockModeType;

@Repository 
public interface OrderRepository extends JpaRepository<Order, Integer> {
    @Query("""
        SELECT o
        FROM Order o
        JOIN o.user u
        WHERE u.id = :userId
        ORDER BY o.createdAt DESC
    """)
    List<Order> searchOrdersOfUser(@Param("userId") Integer userId);

    Optional<Order> findById(Integer id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT o
        FROM Order o
        WHERE o.id = :id
    """)
    Optional<Order> findByIdForUpdate(@Param("id") Integer id);

    @Query("""
        SELECT o.id
        FROM Order o
        WHERE o.status = 'PENDING'
        AND o.paymentMethod = 'VNPAY'
        AND o.expiresAt IS NOT NULL
        AND o.expiresAt <= :cutoff
    """)
    List<Integer> findExpiredPendingVNPayOrderIds(@Param("cutoff") Instant cutoff);

    @Modifying
    @Query("""
        UPDATE Order o
        SET o.status = 'CANCELLED'
        WHERE o.id = :id
        AND o.status NOT IN ('CANCELLED', 'SHIPPING', 'COMPLETED')
    """)
    int cancelOrderIfNotCancelled(@Param("id") int id);

    @Query("""
        SELECT o.id
        FROM Order o
        WHERE o.status = 'SHIPPING'
        AND COALESCE(o.shippedAt, o.createdAt) <= :cutoff
    """)
    List<Integer> findShippingOrderIdsReadyForAutoComplete(@Param("cutoff") Instant cutoff);

    List<Order> findAllByOrderByCreatedAtDesc();

    List<Order> findByStatusOrderByCreatedAtDesc(String status);
}
