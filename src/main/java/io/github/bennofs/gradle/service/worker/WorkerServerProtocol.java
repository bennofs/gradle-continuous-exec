package io.github.bennofs.gradle.service.worker;

import io.github.bennofs.gradle.service.Service;

import java.util.function.Function;

public interface WorkerServerProtocol {
    <R> void execute(Function<Service, R> action);
}
