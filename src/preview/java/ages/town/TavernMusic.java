package ages.town;

import ages.TavernVolume;
import com.google.gson.Gson;
import java.util.*;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** The server sends only a gain. Audio never leaves the local resource pack. */
final class TavernMusic {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("crafttheages-tavern-volume.txt");
    private static final Identifier INDEX=Identifier.parse("crafttheages:tavern.json");
    private static int volume=60,cursor,delay,age;
    private static float target;
    private static Stream sound;
    private static List<Identifier> tracks=List.of();
    private static Object previous;
    private static final class Stream extends AbstractTickableSoundInstance {
        Stream(Identifier id){
            super(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id),SoundSource.RECORDS,RandomSource.create());
            attenuation=SoundInstance.Attenuation.NONE;relative=true;volume=.01F;
        }
        public void tick(){
            volume+=Math.clamp(target-volume,-.017F,.017F);
            if(volume<=0)stop();
        }
    }
    static void register(){
        try{if(Files.isRegularFile(FILE))volume=Math.clamp(Integer.parseInt(Files.readString(FILE).strip()),0,100);}
        catch(Exception ignored){volume=60;}
        TavernVolume.slider=(x,y,w,h)->new AbstractSliderButton(x,y,w,h,label(),volume/100.0){
            protected void updateMessage(){setMessage(label());}
            protected void applyValue(){
                volume=(int)Math.round(value*100);
                try{Files.writeString(FILE,""+volume);}
                catch(java.io.IOException e){System.getLogger("crafttheages").log(System.Logger.Level.WARNING,"Tavern volume",e);}
            }
        };
        ClientTickEvents.END_CLIENT_TICK.register(TavernMusic::tick);
    }
    static int size(){return tracks.size();}
    static boolean playing(){return sound!=null&&Minecraft.getInstance().getSoundManager().isActive(sound);}
    private static Component label(){
        return Component.literal("Tavern music    "+volume+"%    ·    "+(tracks.isEmpty()?"No local pack":"Jukebox channel"));
    }
    private static void load(Minecraft mc,Object key){
        previous=key;tracks=List.of();cursor=0;
        var resource=mc.getResourceManager().getResource(INDEX);
        if(resource.isEmpty())return;
        try(var reader=resource.get().openAsReader()){
            var ids=new Gson().fromJson(reader,String[].class);
            tracks=Arrays.stream(ids).map(Identifier::parse).filter(id->id.getNamespace().equals("crafttheages")
                &&id.getPath().startsWith("tavern.")).limit(4096).toList();
            if(!tracks.isEmpty())cursor=new Random().nextInt(tracks.size());
        }catch(Exception e){System.getLogger("crafttheages").log(System.Logger.Level.WARNING,"Invalid tavern playlist",e);}
    }
    private static void tick(Minecraft mc){
        var manager=mc.getSoundManager();
        if(previous!=mc.level){
            if(sound!=null)manager.stop(sound);
            sound=null;delay=0;age=0;
            load(mc,mc.level);
        }
        target=mc.player==null?0:mc.player.getAttachedOrElse(Taverns.MUSIC,0)*volume*.0001F;
        if(sound!=null){
            if(++age<10||manager.isActive(sound))return;
            if(age<30)delay=100;
            sound=null;
        }
        if(target<=0||mc.isPaused()||delay-->0)return;
        if(tracks.isEmpty()){load(mc,mc.level);delay=100;return;}
        sound=new Stream(tracks.get(cursor));
        cursor=(cursor+1)%tracks.size();age=0;
        manager.play(sound);
    }
    private TavernMusic(){}
}
