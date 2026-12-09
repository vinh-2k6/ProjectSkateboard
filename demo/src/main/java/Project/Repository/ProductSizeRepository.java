package Project.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import Project.Model.Entity.ProductSize;

@Repository
public interface ProductSizeRepository extends JpaRepository<ProductSize, Integer> {
    @Modifying
    @Query("""
        UPDATE ProductSize ps
        SET ps.quantity = ps.quantity - :qty
        WHERE ps.product.id = :productId
        AND ps.size = :size
        AND ps.quantity >= :qty
    """)
    int deductSizeStock(@Param("productId") int productId, @Param("size") int size, @Param("qty") int qty);

    @Modifying
    @Query("""
        UPDATE ProductSize ps
        SET ps.quantity = ps.quantity + :quantity
        WHERE ps.product.id = :productId
        AND ps.size = :size
    """)
    int restoreSizeQuantity(@Param("productId") int productId, @Param("size") Integer size, @Param("quantity") int quantity);
}
