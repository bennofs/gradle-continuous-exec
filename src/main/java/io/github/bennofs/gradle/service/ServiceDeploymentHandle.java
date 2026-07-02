package io.github.bennofs.gradle.service;

import org.gradle.BuildResult;
import org.gradle.api.Action;
import org.gradle.api.file.FileType;
import org.gradle.deployment.internal.Deployment;
import org.gradle.deployment.internal.DeploymentHandle;
import org.gradle.internal.filewatch.PendingChangesListener;
import org.gradle.work.ChangeType;
import org.gradle.work.FileChange;

import javax.annotation.Nonnull;
import javax.inject.Inject;
import java.util.Collection;
import java.util.stream.Collectors;

public class ServiceDeploymentHandle implements Action<BuildResult>, DeploymentHandle, PendingChangesListener {
    private Service instance;
    private int pendingChanges = 0;
    private final ServiceFactory factory;


    @Inject
    public ServiceDeploymentHandle(ServiceFactory factory) {
        this.factory = factory;
    }

    @Override
    public boolean isRunning() {
        return instance != null && instance.isRunning();
    }

    @Override
    public void start(Deployment deployment) {
        if (isRunning()) return;
        instance = factory.spawn(deployment);
    }

    @Override
    public void stop() {
        if (!isRunning()) return;
        instance.stop();
        instance = null;
    }

    private static SimpleFileChange.ChangeType convertChangeType(ChangeType gradleChangeType) {
        switch (gradleChangeType) {
            case ADDED:
                return SimpleFileChange.ChangeType.ADDED;
            case MODIFIED:
                return SimpleFileChange.ChangeType.MODIFIED;
            case REMOVED:
                return SimpleFileChange.ChangeType.REMOVED;
        }
        throw new IllegalArgumentException("invalid ChangeType value: " + gradleChangeType);
    }

    @SuppressWarnings("UnstableApiUsage")
    private static SimpleFileChange.FileType convertFileType(FileType gradleFileType) {
        switch (gradleFileType) {
            case FILE:
                return SimpleFileChange.FileType.FILE;
            case DIRECTORY:
                return SimpleFileChange.FileType.DIRECTORY;
            case MISSING:
                return SimpleFileChange.FileType.MISSING;
        }
        throw new IllegalArgumentException("invalid FileType value: " + gradleFileType);
    }

    @SuppressWarnings("UnstableApiUsage")
    private static SimpleFileChange convertFileChange(FileChange gradleFileChange) {
        return new SimpleFileChange(
                gradleFileChange.getFile(),
                convertChangeType(gradleFileChange.getChangeType()),
                convertFileType(gradleFileChange.getFileType()),
                gradleFileChange.getNormalizedPath()
        );
    }

    public void reload(Collection<FileChange> changes) {
        if (!isRunning()) return;

        instance.reload(changes.stream()
                .map(ServiceDeploymentHandle::convertFileChange)
                .collect(Collectors.toSet())
        );
    }

    @Override
    public void onPendingChanges() {
        synchronized (this) {
            pendingChanges++;
        }
        if (!isRunning()) return;

        instance.outOfDate();
    }

    @Override
    public void execute(@Nonnull BuildResult result) {
        final int remainingChanges;
        synchronized (this) {
            pendingChanges = Math.max(0, pendingChanges - 1);
            remainingChanges = pendingChanges;
        }
        if (!isRunning()) return;

        String error = null;
        if (result.getFailure() != null) {
            final StringBuilder builder = new StringBuilder();
            builder.append(String.format("%s failed: %s", result.getAction(), result.getFailure().getMessage()));

            Throwable throwable = result.getFailure();
            while (throwable.getCause() != null) {
                builder.append("\n> caused by: ");
                builder.append(throwable.getCause().toString());
                throwable = throwable.getCause();
            }
            error = builder.toString();
        }

        instance.buildFinished(remainingChanges == 0, error);
    }
}
