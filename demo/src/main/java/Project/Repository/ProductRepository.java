package Project.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import Project.Model.Entity.Brand;
import Project.Model.Entity.Product;

@Repository 
public interface ProductRepository extends JpaRepository<Product, Integer>{
    Page<Product> findByBrand_name(String brand, Pageable pageable);

    Page<Product> findByCategory_name(String category, Pageable pageable);

    Page<Product> findByBrand_nameAndCategory_name(String brand, String name, Pageable pageable);

    List<Product> findByName(String name);

    @Query("""
        SELECT p
        FROM Product p
        WHERE
            (:keyword IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%')))
            AND (:brand IS NULL OR LOWER(p.brand.name) = LOWER(:brand))
            AND (:minPrice IS NULL OR p.price >= :minPrice)
            AND (:maxPrice IS NULL OR p.price <= :maxPrice)
            AND (:category IS NULL OR LOWER(p.category.name) = LOWER(:category))
    """)
    List<Product> searchProducts(
            @Param("keyword") String keyword,
            @Param("brand") String brand,
            @Param("minPrice") Integer minPrice,
            @Param("maxPrice") Integer maxPrice,
            @Param("category") String category
    );

    @Query("""
        SELECT p
        FROM Product p
        WHERE
            (:brand IS NULL OR LOWER(p.brand.name) = LOWER(:brand))
            AND (:category IS NULL OR LOWER(p.category.name) = LOWER(:category))
            AND (:minPrice IS NULL OR p.price >= :minPrice)
            AND (:maxPrice IS NULL OR p.price <= :maxPrice)
    """)
    Page<Product> filterProducts(
            @Param("brand") String brand,
            @Param("category") String category,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable
    );

    @Modifying
    @Query("""
        UPDATE Product p
        SET p.quantity = p.quantity - :qty
        WHERE p.id = :productId
        AND p.quantity >= :qty
    """)
    int deductProductStock(@Param("productId") int productId, @Param("qty") int qty);

    @Modifying
    @Query("""
        UPDATE Product p
        SET p.quantity = p.quantity + :quantity
        WHERE p.id = :productId
    """)
    int restoreProductQuantity(
        @Param("productId") int productId,
        @Param("quantity") int quantity
    );
}
