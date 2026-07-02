package io.github.bennofs.gradle.service;

import org.gradle.deployment.internal.Deployment;

/**
 * Implements different types of services.
 */
public interface ServiceFactory {
    Service spawn(Deployment deployment);
    boolean isBlockingService();
}
