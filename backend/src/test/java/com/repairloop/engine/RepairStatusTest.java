package com.repairloop.engine;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.repairloop.domain.RepairStatus;

class RepairStatusTest {

    @Test
    void happyPathIsAllowed() {
        RepairStatus[] path = {RepairStatus.SUBMITTED, RepairStatus.DIAGNOSED, RepairStatus.ESTIMATE_PROVIDED,
                RepairStatus.ESTIMATE_APPROVED, RepairStatus.IN_PROGRESS, RepairStatus.COMPLETED};
        for (int i = 0; i < path.length - 1; i++) {
            assertThat(path[i].canTransitionTo(path[i + 1])).as(path[i] + " -> " + path[i + 1]).isTrue();
        }
    }

    @Test
    void cannotSkipStepsOrLeaveTerminalStates() {
        assertThat(RepairStatus.SUBMITTED.canTransitionTo(RepairStatus.IN_PROGRESS)).isFalse();
        assertThat(RepairStatus.DIAGNOSED.canTransitionTo(RepairStatus.ESTIMATE_APPROVED)).isFalse();
        assertThat(RepairStatus.IN_PROGRESS.canTransitionTo(RepairStatus.CANCELLED)).isFalse();
        assertThat(RepairStatus.COMPLETED.allowedNext()).isEmpty();
        assertThat(RepairStatus.CANCELLED.allowedNext()).isEmpty();
    }
}
