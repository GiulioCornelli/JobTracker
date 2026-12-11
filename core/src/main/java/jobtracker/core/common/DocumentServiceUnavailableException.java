package jobtracker.core.common;

/** Document-service non raggiungibile o in errore (rete, timeout, 5xx): diventa 503. */
public class DocumentServiceUnavailableException extends RuntimeException {

	public DocumentServiceUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}
}
