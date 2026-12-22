package com.stockpulse.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.NoRepositoryBean;

/** Queries shared by both suggestion tables. */
@NoRepositoryBean
public interface SuggestionRepository<S extends Suggestion> extends JpaRepository<S, Long> {

    @Query("select s from #{#entityName} s where :status is null or s.status = :status order by s.id desc")
    List<S> search(SuggestionStatus status);

    @Query("select s.productId from #{#entityName} s where s.id = :id")
    Optional<String> findProductId(Long id);

    Optional<S> findByPendingKey(String pendingKey);

    List<S> findByProductIdAndStatus(String productId, SuggestionStatus status);

    boolean existsByProductIdAndStatus(String productId, SuggestionStatus status);
}
