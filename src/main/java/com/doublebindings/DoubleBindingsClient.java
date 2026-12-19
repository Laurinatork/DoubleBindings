package com.doublebindings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;

public class DoubleBindingsClient implements ClientModInitializer {
 @Override public void onInitializeClient() {
  ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
   DoubleBindingsConfig.load();
   System.out.println("[DoubleBindings] Ready.");
  });
 }
}
