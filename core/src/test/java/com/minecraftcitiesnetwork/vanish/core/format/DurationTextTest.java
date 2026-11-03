package com.minecraftcitiesnetwork.vanish.core.format;

import java.time.Duration;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class DurationTextTest {

    @Test
    void daysShowDaysAndHours() {
        Assertions.assertEquals("2d 3h", DurationText.ago(Duration.ofDays(2).plusHours(3).plusMinutes(4)));
    }

    @Test
    void hoursShowHoursAndMinutes() {
        Assertions.assertEquals("3h 4m", DurationText.ago(Duration.ofHours(3).plusMinutes(4)));
    }

    @Test
    void shortSpansShowMinutesOnly() {
        Assertions.assertEquals("4m", DurationText.ago(Duration.ofMinutes(4).plusSeconds(30)));
        Assertions.assertEquals("0m", DurationText.ago(Duration.ofSeconds(10)));
    }

    @Test
    void aNegativeSpanFromClockSkewShowsZero() {
        Assertions.assertEquals("0m", DurationText.ago(Duration.ofMinutes(-5)));
    }
}
