package pl.homeautomation.mqtt;
import org.springframework.stereotype.Component;

@Component
public class ShellyMqttPublisher {
    private final ShellyRpcService rpc;
    public ShellyMqttPublisher(ShellyRpcService rpc) { this.rpc = rpc; }
    public ShellyRpcService.RpcCommand setSwitch(boolean on) { return rpc.sendSwitchSet(on); }
    public ShellyRpcService.RpcCommand requestStatus() { return rpc.requestStatus(); }
}
