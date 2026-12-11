package pl.homeautomation.mqtt;

import org.springframework.stereotype.Component;
import pl.homeautomation.rpc.RpcCommand;

@Component
public class ShellyMqttPublisher {
    private final ShellyRpcService rpc;
    public ShellyMqttPublisher(ShellyRpcService rpc) { this.rpc = rpc; }
    public RpcCommand setSwitch(boolean on) { return rpc.sendSwitchSet(on); }
    public RpcCommand requestStatus() { return rpc.requestStatus(); }
}
