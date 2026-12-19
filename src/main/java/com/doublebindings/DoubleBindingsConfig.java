package com.doublebindings;
import com.doublebindings.mixin.KeyBindingAccessor;
import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public final class DoubleBindingsConfig {
 private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
 private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("doublebindings.json");
 private static final Map<String,List<InputUtil.Key>> EXTRA=new LinkedHashMap<>();
 private DoubleBindingsConfig(){}
 public static void load(){
  EXTRA.clear();
  try{
   Files.createDirectories(FILE.getParent()); if(!Files.exists(FILE)) Files.writeString(FILE,"{}");
   JsonObject root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
   for(String id:root.keySet()){
    KeyBinding target=KeyBinding.byId(id); if(target==null||!root.get(id).isJsonArray()) continue;
    List<InputUtil.Key> keys=new ArrayList<>();
    for(JsonElement value:root.getAsJsonArray(id)){
     if(!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isString()) continue;
     InputUtil.Key key=decode(value.getAsString());
     if(key==null||keys.contains(key)||conflicts(key,target)) continue;
     keys.add(key); register(key,target);
    }
    if(!keys.isEmpty()) EXTRA.put(id,keys);
   }
   KeyBinding.updateKeysByCode();
  }catch(Exception e){System.err.println("[DoubleBindings] Config load failed: "+e.getMessage());}
 }
 public static List<InputUtil.Key> getExtraKeys(KeyBinding b){return List.copyOf(EXTRA.getOrDefault(b.getId(),List.of()));}
 public static boolean add(KeyBinding b,InputUtil.Key key){
  if(key==null||key.equals(((KeyBindingAccessor)b).doublebindings$getBoundKey())||conflicts(key,b)) return false;
  List<InputUtil.Key> list=EXTRA.computeIfAbsent(b.getId(),k->new ArrayList<>());
  if(list.contains(key)) return false;
  list.add(key); register(key,b); KeyBinding.updateKeysByCode(); save(); return true;
 }
 public static void remove(KeyBinding b,InputUtil.Key key){
  List<InputUtil.Key> list=EXTRA.get(b.getId()); if(list==null||!list.remove(key)) return;
  Map<InputUtil.Key,List<KeyBinding>> map=KeyBindingAccessor.doublebindings$getKeyToBindings();
  List<KeyBinding> bindings=map.get(key); if(bindings!=null){bindings.remove(b);if(bindings.isEmpty())map.remove(key);}
  if(list.isEmpty())EXTRA.remove(b.getId()); KeyBinding.updateKeysByCode(); save();
 }
 private static boolean conflicts(InputUtil.Key key,KeyBinding target){
  List<KeyBinding> list=KeyBindingAccessor.doublebindings$getKeyToBindings().get(key);
  return list!=null&&list.stream().anyMatch(other->other!=target);
 }
 private static void register(InputUtil.Key key,KeyBinding target){
  List<KeyBinding> list=KeyBindingAccessor.doublebindings$getKeyToBindings().computeIfAbsent(key,k->new ArrayList<>());
  if(!list.contains(target))list.add(target);
 }
 private static InputUtil.Key decode(String s){
  try{String[] p=s.split(":",2);if(p.length!=2)return null;int n=Integer.parseInt(p[1]);
   return switch(p[0]){case "KEYSYM"->InputUtil.Type.KEYSYM.createFromCode(n);case "MOUSE"->InputUtil.Type.MOUSE.createFromCode(n);default->null;};
  }catch(RuntimeException e){return null;}
 }
 private static String encode(InputUtil.Key k){return k.getCategory().name()+":"+k.getCode();}
 private static void save(){
  JsonObject root=new JsonObject();EXTRA.forEach((id,keys)->root.add(id,GSON.toJsonTree(keys.stream().map(DoubleBindingsConfig::encode).toList())));
  try{Files.createDirectories(FILE.getParent());Files.writeString(FILE,GSON.toJson(root));}
  catch(IOException e){System.err.println("[DoubleBindings] Config save failed: "+e.getMessage());}
 }
}
