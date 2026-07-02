package io.github.bennofs.gradle.service.worker;

import javax.annotation.Nullable;

public interface WorkerClientProtocol {
    void started(@Nullable String error);
    void completed(Object result);
    void failed(Exception failure);
}
