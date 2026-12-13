package io.github.pkalogerop.towerDefense.data;

/** A data file is invalid. The message says which file, where in it, and what is wrong. */
public class DataException extends RuntimeException {

    public DataException(String message) {
        super(message);
    }

    public DataException(String message, Throwable cause) {
        super(message, cause);
    }
}
