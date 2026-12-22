package com.stockpulse.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Fields shared by both suggestion types. */
@MappedSuperclass
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class Suggestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String productId;

    private double confidence;

    @Column(nullable = false, columnDefinition = "text")
    private String reasoning;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SuggestionStatus status = SuggestionStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TriggerReason triggerReason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Source source;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    /** Product + reason while PENDING, null once decided. Being unique, it makes a second pending row impossible. */
    @JsonIgnore
    @Column(unique = true)
    private String pendingKey;

    protected Suggestion(String productId, TriggerReason triggerReason, double confidence, String reasoning, Source source) {
        this.productId = productId;
        this.triggerReason = triggerReason;
        this.confidence = confidence;
        this.reasoning = reasoning;
        this.source = source;
        this.pendingKey = pendingKey(productId, triggerReason);
    }

    public static String pendingKey(String productId, TriggerReason reason) {
        return productId + ":" + reason;
    }

    public void decide(SuggestionStatus decision) {
        status = decision;
        pendingKey = null;
    }

    /** What accepting this suggestion does to the product. */
    public abstract void applyTo(Product product);
}
