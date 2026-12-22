package com.stockpulse.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.NoRepositoryBean;

/** Queries shared by both suggestion tables. */
@NoRepositoryBean
public interface SuggestionRepository<S extends Suggestion> extends JpaRepository<S, Long> {

    @Query("select s from #{#entityName} s where :status is null or s.status = :status order by s.id desc")
    List<S> search(SuggestionStatus status);

    boolean existsByProductIdAndStatus(String productId, SuggestionStatus status);
}
