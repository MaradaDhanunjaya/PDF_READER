package com.studynotes;

/**
 * Custom checked exception for recoverable application errors such as
 * invalid PDF files, missing AI configuration, network issues, or file I/O errors.
 */
public class StudyNotesException extends Exception {

    public StudyNotesException(String message) {
        super(message);
    }

    public StudyNotesException(String message, Throwable cause) {
        super(message, cause);
    }
}
