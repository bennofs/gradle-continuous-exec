package io.github.bennofs.gradle.service;

import java.util.Set;

public interface Service {
    void reload(Set<SimpleFileChange> changes);
    void stop();

    void outOfDate();
    void buildFinished(boolean upToDate, String error);

    boolean isRunning();
    void waitForStop();
}
