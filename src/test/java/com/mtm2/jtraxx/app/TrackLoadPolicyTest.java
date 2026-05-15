package com.mtm2.jtraxx.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TrackLoadPolicyTest {
    @Test
    void editableFactoryEnablesMutationCapabilities() {
        TrackLoadPolicy policy = TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.SIT);

        assertEquals(TrackLoadPolicy.SourceKind.SIT, policy.sourceKind());
        assertTrue(policy.isEditable());
        assertTrue(policy.canSaveTxx());
        assertTrue(policy.canWritePod());
    }

    @Test
    void viewOnlyFactoryDisablesMutationCapabilities() {
        TrackLoadPolicy policy = TrackLoadPolicy.viewOnly(TrackLoadPolicy.SourceKind.POD);

        assertEquals(TrackLoadPolicy.SourceKind.POD, policy.sourceKind());
        assertFalse(policy.isEditable());
        assertFalse(policy.canSaveTxx());
        assertFalse(policy.canWritePod());
    }
}
