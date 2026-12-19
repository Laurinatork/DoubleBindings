package com.doublebindings.gui;
import com.doublebindings.DoubleBindingsConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import java.util.List;

public class BindingManagerScreen extends Screen {
 private final Screen parent; private final KeyBinding binding;
 public BindingManagerScreen(Screen parent,KeyBinding binding){super(Text.literal("DoubleBindings"));this.parent=parent;this.binding=binding;}
 @Override protected void init(){
  int c=width/2; List<InputUtil.Key> keys=DoubleBindingsConfig.getExtraKeys(binding);
  int start=height/2-Math.min(keys.size(),6)*13;
  for(int i=0;i<keys.size()&&i<6;i++){InputUtil.Key key=keys.get(i);int y=start+i*26;
   addDrawableChild(ButtonWidget.builder(Text.literal("×"),b->{DoubleBindingsConfig.remove(binding,key);clearAndInit();}).dimensions(c+75,y,24,20).build());
  }
  int y=Math.max(height/2+40,start+Math.min(keys.size(),6)*26+8);
  addDrawableChild(ButtonWidget.builder(Text.literal("+  Add key"),b->client.setScreen(new KeyCaptureScreen(this,binding))).dimensions(c-100,y,200,20).build());
  addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"),b->client.setScreen(parent)).dimensions(c-100,y+26,200,20).build());
 }
 @Override public void render(DrawContext ctx,int mx,int my,float delta){
  renderBackground(ctx,mx,my,delta);
  ctx.drawCenteredTextWithShadow(textRenderer,Text.literal("Extra keys for: "+binding.getBoundKeyLocalizedText().getString()),width/2,32,0xFFFFFF);
  ctx.drawCenteredTextWithShadow(textRenderer,Text.literal("Click × to remove a key"),width/2,55,0xAAAAAA);
  List<InputUtil.Key> keys=DoubleBindingsConfig.getExtraKeys(binding);int start=height/2-Math.min(keys.size(),6)*13;
  for(int i=0;i<keys.size()&&i<6;i++)ctx.drawTextWithShadow(textRenderer,keys.get(i).getLocalizedText(),width/2-90,start+i*26+6,0xFFFFFF);
  super.render(ctx,mx,my,delta);
 }
 @Override public void close(){client.setScreen(parent);}
}
