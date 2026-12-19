package com.doublebindings.gui;
import com.doublebindings.DoubleBindingsConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

public class KeyCaptureScreen extends Screen {
 private final Screen parent;private final KeyBinding binding;
 public KeyCaptureScreen(Screen parent,KeyBinding binding){super(Text.literal("Add alternate key"));this.parent=parent;this.binding=binding;}
 @Override public void render(DrawContext ctx,int mx,int my,float delta){
  renderBackground(ctx,mx,my,delta);
  ctx.drawCenteredTextWithShadow(textRenderer,Text.literal("Press a keyboard or mouse button"),width/2,height/2-10,0xFFFFFF);
  ctx.drawCenteredTextWithShadow(textRenderer,Text.literal("Escape to cancel"),width/2,height/2+12,0xAAAAAA);
  super.render(ctx,mx,my,delta);
 }
 @Override public boolean keyPressed(KeyInput input){
  if(input.isEscape()){client.setScreen(parent);return true;}
  finish(InputUtil.fromKeyCode(input));return true;
 }
 @Override public boolean mouseClicked(Click click,boolean doubled){finish(InputUtil.Type.MOUSE.createFromCode(click.button()));return true;}
 private void finish(InputUtil.Key key){if(DoubleBindingsConfig.add(binding,key))client.setScreen(parent);else client.setScreen(new KeyCaptureScreen(parent,binding));}
 @Override public void close(){client.setScreen(parent);}
}
