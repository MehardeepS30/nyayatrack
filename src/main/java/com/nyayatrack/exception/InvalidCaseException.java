package com.nyayatrack.exception;

/**
 * Checked exception for input or rule problems the user can fix,
 * e.g. a blank case number or a verdict dated before filing.
 * The screens catch it and show the message in a dialog.
 */
public class InvalidCaseException extends Exception {
    public InvalidCaseException(String message) {
        super(message);
    }
}
