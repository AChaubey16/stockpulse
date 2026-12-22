package com.stockpulse.loop;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class SpikeDetector {

    private final double multiplier;
    private final int minVelocityWithoutPeers;

    public SpikeDetector(@Value("${stockpulse.spike.multiplier}") double multiplier,
                         @Value("${stockpulse.spike.min-velocity-without-peers}") int minVelocityWithoutPeers) {
        this.multiplier = multiplier;
        this.minVelocityWithoutPeers = minVelocityWithoutPeers;
    }

    /** @param peerAverage average of the OTHER products in the category, 0 when there is nothing to compare with */
    public boolean isSpike(int velocity, double peerAverage) {
        return peerAverage == 0 ? velocity >= minVelocityWithoutPeers : velocity > multiplier * peerAverage;
    }
}
