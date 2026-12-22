package com.stockpulse;

import static org.assertj.core.api.Assertions.assertThat;

import com.stockpulse.loop.SpikeDetector;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SpikeDetectorTest {

    @ParameterizedTest
    @CsvSource({
            "21, 7, false", // exactly 3x is not above 3x
            "22, 7, true",
            "9,  0, false", // no peers to compare with: needs 10
            "10, 0, true",
    })
    void spike(int velocity, double peerAverage, boolean expected) {
        assertThat(new SpikeDetector(3, 10).isSpike(velocity, peerAverage)).isEqualTo(expected);
    }
}
