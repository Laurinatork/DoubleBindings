package com.doublebindings.mixin;
import com.doublebindings.gui.BindingManagerScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.option.ControlsListWidget;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
import java.util.ArrayList;
import java.util.List;

@Mixin(ControlsListWidget.KeyBindingEntry.class)
public abstract class KeyBindingEntryMixin {
 @Shadow @Final private KeyBinding binding;
 @Shadow @Final private ButtonWidget resetButton;
 @Unique private ButtonWidget doublebindings$manageButton;
 @Inject(method="<init>",at=@At("TAIL"))
 private void doublebindings$init(KeyBinding binding,Text name,CallbackInfo ci){
  doublebindings$manageButton=ButtonWidget.builder(Text.literal("+"),b->{
   MinecraftClient mc=MinecraftClient.getInstance();mc.setScreen(new BindingManagerScreen(mc.currentScreen,this.binding));
  }).dimensions(0,0,20,20).build();
 }
 @Inject(method="render",at=@At("TAIL"))
 private void doublebindings$render(DrawContext ctx,int mouseX,int mouseY,boolean hovered,float delta,CallbackInfo ci){
  if(doublebindings$manageButton!=null){
   doublebindings$manageButton.setPosition(resetButton.getX()+resetButton.getWidth()+4,resetButton.getY());
   doublebindings$manageButton.render(ctx,mouseX,mouseY,delta);
  }
 }
 @Inject(method="children",at=@At("RETURN"),cancellable=true)
 private void doublebindings$children(CallbackInfoReturnable<List<? extends Element>> cir){
  List<Element> list=new ArrayList<>(cir.getReturnValue());list.add(doublebindings$manageButton);cir.setReturnValue(list);
 }
}
