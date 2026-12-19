package com.doublebindings;
import net.fabricmc.api.ClientModInitializer;

public class DoubleBindingsClient implements ClientModInitializer {
 @Override public void onInitializeClient() {
  DoubleBindingsConfig.load();
  System.out.println("[DoubleBindings] Ready.");
 }
}
