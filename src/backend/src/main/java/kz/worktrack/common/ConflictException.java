package kz.worktrack.common;

/** The request contradicts the current state of the data (409). */
public class ConflictException extends RuntimeException {

	public ConflictException(String message) {
		super(message);
	}

}
