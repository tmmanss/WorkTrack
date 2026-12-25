package kz.worktrack.common;

/** The object does not exist or belongs to another organization (404). */
public class NotFoundException extends RuntimeException {

	public NotFoundException(String message) {
		super(message);
	}

}
