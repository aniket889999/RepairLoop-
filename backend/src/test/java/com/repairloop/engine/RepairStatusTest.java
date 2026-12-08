package com.repairloop.engine;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.repairloop.domain.RepairStatus;

class RepairStatusTest {

    @Test
    void sixStageHappyPathIsAllowed() {
        RepairStatus[] path = {RepairStatus.SUBMITTED, RepairStatus.TECHNICIAN_ASSIGNED, RepairStatus.INSPECTION,
                RepairStatus.QUOTATION_PROVIDED, RepairStatus.IN_PROGRESS, RepairStatus.COMPLETED};
        for (int i = 0; i < path.length - 1; i++) {
            assertThat(path[i].canTransitionTo(path[i + 1])).as(path[i] + " -> " + path[i + 1]).isTrue();
        }
        assertThat(RepairStatus.stages()).containsExactly(path);
        assertThat(RepairStatus.COMPLETED.getLabel()).isEqualTo("Repair Completed");
    }

    @Test
    void declineOrRejectGoesBackToSubmitted() {
        assertThat(RepairStatus.TECHNICIAN_ASSIGNED.canTransitionTo(RepairStatus.SUBMITTED)).isTrue();
        assertThat(RepairStatus.QUOTATION_PROVIDED.canTransitionTo(RepairStatus.SUBMITTED)).isTrue();
    }

    @Test
    void cannotSkipStepsOrLeaveTerminalStates() {
        assertThat(RepairStatus.SUBMITTED.canTransitionTo(RepairStatus.IN_PROGRESS)).isFalse();
        assertThat(RepairStatus.TECHNICIAN_ASSIGNED.canTransitionTo(RepairStatus.QUOTATION_PROVIDED)).isFalse();
        assertThat(RepairStatus.INSPECTION.canTransitionTo(RepairStatus.IN_PROGRESS)).isFalse();
        assertThat(RepairStatus.IN_PROGRESS.canTransitionTo(RepairStatus.CANCELLED)).isFalse();
        assertThat(RepairStatus.COMPLETED.allowedNext()).isEmpty();
        assertThat(RepairStatus.CANCELLED.allowedNext()).isEmpty();
    }
}
