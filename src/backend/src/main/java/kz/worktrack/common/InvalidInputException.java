package kz.worktrack.common;

/** A rule that Bean Validation cannot express is broken by one request field (400). */
public class InvalidInputException extends RuntimeException {

	private final String field;

	public InvalidInputException(String field, String message) {
		super(message);
		this.field = field;
	}

	public String getField() {
		return field;
	}

}
