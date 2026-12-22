package com.stockpulse.loop;

import com.stockpulse.domain.TriggerReason;

/** "Something changed on this product that merchandising should know about." */
public record ProductSignal(String productId, TriggerReason reason) {
}
