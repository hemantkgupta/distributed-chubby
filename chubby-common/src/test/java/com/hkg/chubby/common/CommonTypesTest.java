package com.hkg.chubby.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class CommonTypesTest {
    @Test
    void pathParentAndNameAreStable() {
        PathName path = new PathName("/bigtable/root");

        assertThat(path.parent()).isEqualTo(new PathName("/bigtable"));
        assertThat(path.name()).isEqualTo("root");
        assertThat(PathName.ROOT.parent()).isEqualTo(PathName.ROOT);
    }

    @Test
    void rejectsInvalidPaths() {
        assertThatThrownBy(() -> new PathName("relative"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PathName("/a/"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void configComputesQuorum() {
        assertThat(ChubbyConfig.localDefault().quorumSize()).isEqualTo(3);
    }

    @Test
    void fakeClockAdvancesDeterministically() {
        FakeClock clock = new FakeClock(10);

        assertThat(clock.advance(Duration.ofMillis(7))).isEqualTo(17);
        assertThat(clock.nowMillis()).isEqualTo(17);
    }
}
