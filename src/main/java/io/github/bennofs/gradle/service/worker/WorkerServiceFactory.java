package io.github.bennofs.gradle.service.worker;

import io.github.bennofs.gradle.service.Service;
import io.github.bennofs.gradle.service.ServiceFactory;
import org.gradle.api.tasks.Nested;
import org.gradle.deployment.internal.Deployment;
import org.gradle.process.internal.JavaExecHandleBuilder;
import org.gradle.process.internal.worker.WorkerProcess;
import org.gradle.process.internal.worker.WorkerProcessBuilder;
import org.gradle.process.internal.worker.WorkerProcessFactory;

import javax.inject.Inject;

public class WorkerServiceFactory implements ServiceFactory {
    private final WorkerServiceSpec spec;
    private final WorkerProcessFactory workerProcessFactory;

    @Inject
    public WorkerServiceFactory(WorkerProcessFactory workerProcessFactory, WorkerServiceSpec spec) {
        this.workerProcessFactory = workerProcessFactory;
        this.spec = spec;
    }

    @Nested
    public WorkerServiceSpec getSpec() {
        return spec;
    }


    @Override
    public Service spawn(Deployment deployment) {
        final WorkerProcessBuilder builder = this.workerProcessFactory.create(new WorkerAction(spec));
        builder.applicationClasspath(spec.getClasspath());
        final JavaExecHandleBuilder javaCommand = builder.getJavaCommand();
        javaCommand.workingDir(spec.getWorkingDir());

        final WorkerProcess worker = builder.build();
        worker.start();

        try {
            return WorkerService.create(worker, deployment);
        } catch (InterruptedException e) {
            throw new RuntimeException("connecting to the worker was interrupted unexpectedly", e);
        }
    }

    @Override
    public boolean isBlockingService() {
        return spec.isBlocking();
    }
}
