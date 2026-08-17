package com.demo.upimesh;

import com.demo.upimesh.service.MeshTrustService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MeshTrustServiceTest {
    @Test
    void maliciousNodeIsQuarantinedAfterRepeatedAttacks() {
        MeshTrustService trust = new MeshTrustService();
        trust.registerDevice("phone-stranger3");
        trust.simulateAttack("phone-stranger3", "TAMPERED"); // 75
        trust.simulateAttack("phone-stranger3", "REPLAY");   // 55
        trust.simulateAttack("phone-stranger3", "REPLAY");   // 35
        trust.simulateAttack("phone-stranger3", "TAMPERED"); // 10
        assertEquals(10, trust.snapshot("phone-stranger3").score());
        assertTrue(trust.snapshot("phone-stranger3").quarantined());
        assertFalse(trust.isAllowed("phone-stranger3"));
    }

    @Test
    void validDeliveryKeepsAHealthyNodeAtMaxTrust() {
        MeshTrustService trust = new MeshTrustService();
        trust.registerDevice("phone-bridge");
        trust.rewardForward("phone-bridge");
        assertEquals(100, trust.snapshot("phone-bridge").score());
        assertEquals(0, trust.snapshot("phone-bridge").threats());
    }
}
