package com.stockpulse.domain;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ProductRepository extends JpaRepository<Product, String> {

    @Query("""
            select p from Product p
            where (:status is null or p.status = :status) and (:category is null or p.category = :category)
            order by p.id""")
    List<Product> search(ProductStatus status, Category category);

    /** Every write starts here, so concurrent orders queue up for the row instead of failing on @Version. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findForUpdate(String id);

    /** Average velocity of the OTHER products in the category; 0 when there are none. */
    @Query("select coalesce(avg(p.demandVelocity), 0) from Product p where p.category = :category and p.id <> :excludedId")
    double averagePeerVelocity(Category category, String excludedId);

    boolean existsBySku(String sku);
}
