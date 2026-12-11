package pl.homeautomation.rpc;

public class RpcTimeoutException extends RuntimeException {
    public RpcTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
