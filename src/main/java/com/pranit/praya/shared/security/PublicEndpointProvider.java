package com.pranit.praya.shared.security;

/**
 * Allows any application module to contribute public (unauthenticated) HTTP path patterns
 * without depending on the auth module's internals.
 */
@FunctionalInterface
public interface PublicEndpointProvider {

    String[] publicEndpoints();
}
