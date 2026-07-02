package io.github.bennofs.gradle.service;

import java.io.File;
import java.io.Serializable;

public class SimpleFileChange implements Serializable {
    private static final long serialVersionUID = 6539490621478908599L;

    private final File file;
    private final ChangeType changeType;
    private final FileType fileType;
    private final String normalizedPath;


    public enum FileType {
        FILE,
        DIRECTORY,
        MISSING;
    }

    public enum ChangeType {
        ADDED,
        MODIFIED,
        REMOVED;
    }

    public SimpleFileChange(File file, ChangeType changeType, FileType fileType, String normalizedPath) {
        this.file = file;
        this.changeType = changeType;
        this.fileType = fileType;
        this.normalizedPath = normalizedPath;
    }

    public File getFile() {
        return file;
    }

    public ChangeType getChangeType() {
        return changeType;
    }

    public FileType getFileType() {
        return fileType;
    }

    public String getNormalizedPath() {
        return normalizedPath;
    }
}
