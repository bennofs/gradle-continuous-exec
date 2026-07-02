package io.github.bennofs.gradle.service;

import io.github.bennofs.gradle.service.worker.WorkerServiceFactory;
import io.github.bennofs.gradle.service.worker.WorkerServiceSpec;
import org.gradle.api.Action;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.internal.file.FileCollectionFactory;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Nested;
import org.gradle.api.tasks.TaskAction;
import org.gradle.deployment.internal.DeploymentRegistry;
import org.gradle.internal.filewatch.PendingChangesManager;
import org.gradle.work.FileChange;
import org.gradle.work.Incremental;
import org.gradle.work.InputChanges;

import javax.inject.Inject;
import java.util.ArrayList;

import static org.gradle.deployment.internal.DeploymentRegistry.ChangeBehavior.BLOCK;
import static org.gradle.deployment.internal.DeploymentRegistry.ChangeBehavior.NONE;

public class ServiceTask extends DefaultTask {
    private final DeploymentRegistry deploymentRegistry;
    private final  PendingChangesManager pendingChangesManager;

    private final ConfigurableFileCollection watch;
    private final ObjectFactory objectFactory;
    private final FileCollectionFactory fileCollectionFactory;
    private ServiceFactory serviceFactory;

    @Inject
    public ServiceTask(ObjectFactory objectFactory, FileCollectionFactory fileCollectionFactory, DeploymentRegistry deploymentRegistry, PendingChangesManager pendingChangesManager) {
        this.objectFactory = objectFactory;
        this.fileCollectionFactory = fileCollectionFactory;
        this.deploymentRegistry = deploymentRegistry;
        this.pendingChangesManager = pendingChangesManager;

        this.watch = this.getProject().files();

        // the task should execute at least once in a continuous run, even if all inputs are up-to-date
        // so we add a up-to-date check that returns false if no deployment exists yet
        this.getOutputs().upToDateWhen(task ->
                deploymentRegistry.get(task.getPath(), ServiceDeploymentHandle.class) != null);
    }

    @TaskAction
    public void execute(InputChanges changes) throws InterruptedException {
        if (serviceFactory == null) {
            throw new RuntimeException("no service implementation configured for ServiceTask " + getPath() + "\n" +
                    "You must configure either worker { ... } or exec { ... } blocks.");
        }

        String deploymentId = getPath();
        ServiceDeploymentHandle handle = deploymentRegistry.get(deploymentId, ServiceDeploymentHandle.class);

        if (handle == null) {
            final ServiceDeploymentHandle deployed = deploymentRegistry.start(
                    deploymentId,
                    serviceFactory.isBlockingService() ? BLOCK : NONE,
                    ServiceDeploymentHandle.class,
                    serviceFactory);

            pendingChangesManager.addListener(deployed);
            getProject().getGradle().buildFinished(deployed);
        } else {
            // build listener registrations are cleared between rebuilds, so register it again
            getProject().getGradle().buildFinished(handle);


            final ArrayList<FileChange> watchChanges = new ArrayList<>();
            changes.getFileChanges(watch).forEach(watchChanges::add);

            handle.reload(watchChanges);
        }
    }

    public void worker(Action<WorkerServiceSpec> configure) {
        final WorkerServiceSpec spec = new WorkerServiceSpec(objectFactory, fileCollectionFactory);
        spec.setWorkingDir(getProject().getProjectDir());
        configure.execute(spec);
        this.serviceFactory = objectFactory.newInstance(WorkerServiceFactory.class, spec);
    }

    @Nested
    public ServiceFactory getServiceFactory() {
        return serviceFactory;
    }

    /**
     * Configure the paths that are watched for changes.
     * Only paths that are contained in the file collection will be passed as "changed files" to the service.
     * Directories in this collection are watched recursively.
     *
     * Example usage: {@code getWatch().file(...)} or {@code getWatch().directory(...)}
     *
     * @return Mutable collection of watched files and directories
     */
    @Incremental
    @InputFiles
    public ConfigurableFileCollection getWatch() {
        return watch;
    }
}
