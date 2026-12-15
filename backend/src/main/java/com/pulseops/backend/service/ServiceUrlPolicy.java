package com.pulseops.backend.service;

import com.pulseops.backend.exception.ServiceTargetNotAllowedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class ServiceUrlPolicy {

    private static final Pattern DNS_HOST = Pattern.compile(
        "(?=.{1,253}$)(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)"
            + "(?:\\.(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?))*"
    );

    private final Set<AllowedDestination> allowedDestinations;

    public ServiceUrlPolicy(
            @Value("${pulseops.monitoring.allowed-hosts:}")
            String allowedHosts) {
        this.allowedDestinations = Arrays.stream(allowedHosts.split(","))
            .map(String::trim)
            .filter(target -> !target.isEmpty())
            .map(ServiceUrlPolicy::parseConfiguredTarget)
            .collect(Collectors.toUnmodifiableSet());
    }

    public URI validate(String value) {
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException exception) {
            throw denied();
        }

        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null || host == null
                || !(scheme.equalsIgnoreCase("http")
                    || scheme.equalsIgnoreCase("https"))
                || uri.getRawUserInfo() != null
                || uri.getFragment() != null) {
            throw denied();
        }

        String normalizedHost = normalizeRequestHost(host);
        int port = uri.getPort() == -1
            ? defaultPort(scheme)
            : uri.getPort();
        boolean approved = allowedDestinations.contains(
                new AllowedDestination(normalizedHost, port)
            )
            || (port == defaultPort(scheme)
                && allowedDestinations.contains(
                    new AllowedDestination(normalizedHost, null)
                ));

        if (port < 1 || port > 65535 || !approved) {
            throw denied();
        }

        return uri;
    }

    private static AllowedDestination parseConfiguredTarget(String target) {
        URI authority;
        try {
            authority = URI.create("//" + target);
        } catch (IllegalArgumentException exception) {
            throw invalidConfiguration();
        }

        String host = authority.getHost();
        if (host == null || authority.getRawUserInfo() != null
                || (authority.getRawPath() != null
                    && !authority.getRawPath().isEmpty())
                || authority.getRawQuery() != null
                || authority.getRawFragment() != null) {
            throw invalidConfiguration();
        }

        String normalized = host.toLowerCase(Locale.ROOT);
        if (normalized.endsWith(".")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (!isDnsHost(normalized)) {
            throw invalidConfiguration();
        }

        int port = authority.getPort();
        if (port == 0 || port > 65535 || port < -1) {
            throw invalidConfiguration();
        }
        return new AllowedDestination(normalized, port == -1 ? null : port);
    }

    private static IllegalStateException invalidConfiguration() {
        return new IllegalStateException(
            "pulseops.monitoring.allowed-hosts must contain exact DNS hostnames, "
                + "optionally with a port"
        );
    }

    private static String normalizeRequestHost(String host) {
        String normalized = host.toLowerCase(Locale.ROOT);
        if (normalized.endsWith(".")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (!isDnsHost(normalized)) {
            throw denied();
        }
        return normalized;
    }

    private static boolean isDnsHost(String host) {
        return DNS_HOST.matcher(host).matches()
            && !host.matches("[0-9.]+")
            && !host.matches("(?i)0x[0-9a-f]+");
    }

    private static int defaultPort(String scheme) {
        return scheme.equalsIgnoreCase("https") ? 443 : 80;
    }

    private static ServiceTargetNotAllowedException denied() {
        return new ServiceTargetNotAllowedException(
            "Service URL must use an approved hostname and port."
        );
    }

    private record AllowedDestination(String host, Integer port) {
    }
}
