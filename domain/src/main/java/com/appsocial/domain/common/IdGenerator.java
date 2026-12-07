package com.appsocial.domain.common;

import java.util.UUID;

/**
 * Abstraction for one-time operationId and entityId generation.
 */
@FunctionalInterface
public interface IdGenerator {
    IdGenerator RANDOM_UUID = () -> UUID.randomUUID().toString();

    String nextId();
}
