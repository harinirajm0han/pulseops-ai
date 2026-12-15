package com.pulseops.backend.service;

import com.pulseops.backend.exception.ServiceTargetNotAllowedException;
import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ServiceUrlPolicyTest {

    @Test
    void deniesAllTargetsWhenAllowlistIsEmpty() {
        ServiceUrlPolicy policy = new ServiceUrlPolicy("");

        assertThrows(
            ServiceTargetNotAllowedException.class,
            () -> policy.validate("https://health.example.test/health")
        );
    }

    @Test
    void allowsOnlyExactConfiguredDnsHostnames() {
        ServiceUrlPolicy policy =
            new ServiceUrlPolicy("health.example.test,api.example.test");

        URI target = policy.validate("https://health.example.test/health");

        assertEquals("health.example.test", target.getHost());
        assertThrows(
            ServiceTargetNotAllowedException.class,
            () -> policy.validate("https://other.example.test/health")
        );
    }

    @Test
    void rejectsIpLiteralsCustomPortsAndCredentials() {
        ServiceUrlPolicy policy =
            new ServiceUrlPolicy("health.example.test");

        assertThrows(
            ServiceTargetNotAllowedException.class,
            () -> policy.validate("http://127.0.0.1/health")
        );
        assertThrows(
            ServiceTargetNotAllowedException.class,
            () -> policy.validate("https://health.example.test:8443/health")
        );
        assertThrows(
            ServiceTargetNotAllowedException.class,
            () -> policy.validate(
                "https://user:password@health.example.test/health"
            )
        );
    }
}
