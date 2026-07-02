package io.github.bennofs.gradle.service.worker;

import org.gradle.api.file.*;
import org.gradle.api.internal.file.FileCollectionFactory;
import org.gradle.api.jvm.ModularitySpec;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Nested;
import org.gradle.internal.jvm.DefaultModularitySpec;

import javax.inject.Inject;
import java.io.*;

public class WorkerServiceSpec implements Serializable {
    private static final long serialVersionUID = -2359334829615013815L;
    private boolean blocking = false;
    private final Property<String> mainClass;
    private ConfigurableFileCollection classpath;
    private final ModularitySpec modularitySpec;
    private Property<File> workingDir;

    private final FileCollectionFactory fileCollectionFactory;

    @Inject
    public WorkerServiceSpec(ObjectFactory objectFactory, FileCollectionFactory fileCollectionFactory) {
        mainClass = objectFactory.property(String.class);
        classpath = fileCollectionFactory.configurableFiles("classpath");
        modularitySpec = objectFactory.newInstance(DefaultModularitySpec.class);
        workingDir = objectFactory.property(File.class);

        this.fileCollectionFactory = fileCollectionFactory;
    }

    @Input
    public Property<String> getMainClass() {
        return mainClass;
    }

    public void setMainClass(String name) {
        this.mainClass.set(name);
    }

    @Input
    Property<File> getWorkingDir() {
        return workingDir;
    }

    public void setWorkingDir(File dir) {
        workingDir.set(dir);
    }

    @Classpath
    public ConfigurableFileCollection getClasspath() {
        return classpath;
    }

    public void setClasspath(FileCollection classpath) {
        this.classpath = fileCollectionFactory.configurableFiles("classpath");
        this.classpath.setFrom(classpath);
    }

    @Internal
    public boolean isBlocking() {
        return blocking;
    }

    public void setBlocking(boolean blocking) {
        this.blocking = blocking;
    }

    @SuppressWarnings("UnstableApiUsage")
    @Nested
    public ModularitySpec getModularity() {
        return modularitySpec;

    }
}
