package io.github.bennofs.gradle.service.worker;

import io.github.bennofs.gradle.service.Service;
import io.github.bennofs.gradle.service.SimpleFileChange;
import org.gradle.api.model.ObjectFactory;
import org.gradle.deployment.internal.Deployment;
import org.gradle.internal.UncheckedException;
import org.gradle.internal.dispatch.StreamCompletion;
import org.gradle.process.internal.worker.WorkerProcess;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;

public class WorkerService implements Service, WorkerClientProtocol, StreamCompletion {
    private final WorkerProcess worker;
    private final WorkerServerProtocol workerServerProtocol;
    private final Deployment deployment;
    private final SynchronousQueue<Optional<String>> started = new SynchronousQueue<>();

    private boolean running;

    public WorkerService(WorkerProcess worker, WorkerServerProtocol workerServerProtocol, Deployment deployment) {
        this.worker = worker;
        this.deployment = deployment;
        this.workerServerProtocol = workerServerProtocol;
        this.running = true;
    }


    public static Service create(WorkerProcess worker, Deployment deployment) throws InterruptedException {
        final WorkerServerProtocol workerServerProtocol = worker.getConnection().addOutgoing(WorkerServerProtocol.class);
        final WorkerService service = new WorkerService(worker, workerServerProtocol, deployment);
        worker.getConnection().addIncoming(WorkerClientProtocol.class, service);
        worker.getConnection().connect();

        final Optional<String> error = service.started.poll(10, TimeUnit.SECONDS);
        if (error == null) {
            throw new RuntimeException("service startup timed out, this is a bug in gradle-service.");
        }

        if (error.isPresent()) {
            throw new RuntimeException("cannot start service: " + error.get());
        }

        return service;
    }

    private final SynchronousQueue<Response> response = new SynchronousQueue<>();

    private final static class Response {
        public final boolean failed;
        public final Object value;
        public Exception exception;

        public Response(boolean failed, Object value, Exception exception) {
            this.failed = failed;
            this.value = value;
            this.exception = exception;
        }

        public static Response failed(Exception fail) {
            return new Response(true, null, fail);
        }

        public static Response completed(Object value) {
            return new Response(false, value, null);
        }
    }


    @Override
    public void reload(Set<SimpleFileChange> changes) {
        callVoid(s -> s.reload(changes));
    }

    @Override
    public void stop() {
        callVoid(Service::stop);
        worker.waitForStop();
    }

    @Override
    public void outOfDate() {
        callVoid(Service::outOfDate);
    }

    @Override
    public void buildFinished(boolean upToDate, String error) {
        callVoid(s -> s.buildFinished(upToDate, error));
    }

    @Override
    public boolean isRunning() {
        return this.running && call(Service::isRunning);
    }

    @Override
    public void started(String errorMessage) {
        try {
            this.started.put(Optional.ofNullable(errorMessage));
        } catch (InterruptedException e) {
            throw new RuntimeException("unexpected interrupt", e);
        }
    }

    public void callVoid(Consumer<Service> action) {
        call(v -> {
            action.accept(v);
            return null;
        });
    }

    public synchronized <R> R call(Function<Service, R> action) {
        workerServerProtocol.execute(action);
        final Response r;
        try {
            r = response.take();
        } catch (InterruptedException e) {
            throw new RuntimeException("unexpected interrupt", e);
        }
        if (r.failed) {
            UncheckedException.throwAsUncheckedException(r.exception);
        }
        //noinspection unchecked
        return (R)r.value;
    }

    @Override
    public void endStream() {
        this.running = false;
    }

    @Override
    public void completed(Object result) {
        try {
            this.response.put(Response.completed(result));
        } catch (InterruptedException e) {
            UncheckedException.throwAsUncheckedException(e);
        }
    }

    @Override
    public void failed(Exception failure) {
        try {
            this.response.put(Response.failed(failure));
        } catch (InterruptedException e) {
            UncheckedException.throwAsUncheckedException(e);
        }
    }

    @Override
    public void waitForStop() {
        worker.waitForStop();
    }
}
