package io.github.bennofs.gradle.service.worker;

import io.github.bennofs.gradle.service.Service;
import org.gradle.api.Action;
import org.gradle.internal.classloader.ClasspathUtil;
import org.gradle.process.internal.worker.WorkerProcessContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.io.Serializable;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

public class WorkerAction implements Action<WorkerProcessContext>, Serializable, WorkerServerProtocol {
    private static final Logger LOGGER = LoggerFactory.getLogger(WorkerAction.class);

    private static final long serialVersionUID = 8534964433886692778L;
    private final String mainClassName;

    private WorkerClientProtocol workerClientProtocol;
    private Service implementation;

    public WorkerAction(WorkerServiceSpec spec) {
        this.mainClassName = spec.getMainClass().get();
    }

    @Override
    public void execute(WorkerProcessContext workerProcessContext) {
        workerProcessContext.getServerConnection().addIncoming(WorkerServerProtocol.class, this);
        workerClientProtocol = workerProcessContext.getServerConnection().addOutgoing(WorkerClientProtocol.class);
        workerProcessContext.getServerConnection().connect();

        final Class<?> mainClass;
        try {
            mainClass = ClassLoader.getSystemClassLoader().loadClass(mainClassName);
        } catch (ClassNotFoundException e) {
            final List<File> classpath = ClasspathUtil.getClasspath(ClassLoader.getSystemClassLoader()).getAsFiles();

            final String classpathStr = classpath.stream()
                    .map(f -> "- " + f.toString())
                    .collect(Collectors.joining("\n"));
            workerClientProtocol.started("main class " + mainClassName + " not found: " + e.getMessage() + "\n" +
                    "classpath (" + classpath.size() + " entries):\n" + classpathStr);
            return;
        }

        final Constructor<?> constructor;
        try {
            constructor = mainClass.getDeclaredConstructor();
        } catch (NoSuchMethodException e) {
            workerClientProtocol.started("main class " + mainClassName + " has no default constructor: " + e.getMessage());
            return;
        }

        try {
            implementation = (Service)constructor.newInstance();
        } catch (InstantiationException e) {
            workerClientProtocol.started("main class " + mainClassName + " must not be abstract");
        } catch (IllegalAccessException e) {
            workerClientProtocol.started("constructor of main class " + mainClassName + " is not accessible: " + e.getMessage());
        } catch (InvocationTargetException e) {
            final ByteArrayOutputStream messageStream = new ByteArrayOutputStream();
            e.getTargetException().printStackTrace(new PrintStream(messageStream));
            workerClientProtocol.started("constructor of main class " + mainClassName + " threw an exception:\n" +
                    new String(messageStream.toByteArray()));
        } catch (ClassCastException e) {
            workerClientProtocol.started("main class " + mainClassName + " does not implement Service interface");
        }

        workerClientProtocol.started(null);
        implementation.waitForStop();
    }


    @Override
    public <R> void execute(Function<Service, R> action) {
        try {
            workerClientProtocol.completed(action.apply(implementation));
        } catch (Exception exception) {
            workerClientProtocol.failed(exception);
        }

    }
}
