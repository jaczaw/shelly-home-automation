package pl.homeautomation.rpc;

public class RpcSendException extends RuntimeException {
    private final String status;

    public RpcSendException(String status, String message) {
        super(message);
        this.status = status;
    }

    public String status() {
        return status;
    }
}
