package ages.town;

import ages.TavernVolume;
import com.google.gson.Gson;
import java.util.*;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;

/** Both playlists stay local. The room and distance come from the server. */
public final class TavernMusic {
    private static final System.Logger LOG=System.getLogger("crafttheages");
    private static final Channel MUSIC=new Channel("Tavern music","volume",60,SoundSource.RECORDS);
    private static final Channel CROWD=new Channel("Tavern ambience","ambience",35,SoundSource.AMBIENT);
    private static List<Identifier> shared=List.of(),alehouse=List.of(),gamesHall=List.of(),crowd=List.of();
    private static boolean dirty=true;
    private static Object previous;
    private static int preview=-1;

    private static final class Stream extends AbstractTickableSoundInstance {
        float target;
        Stream(Identifier id,SoundSource category,float gain){
            super(SoundEvent.createVariableRangeEvent(id),category,RandomSource.create());
            attenuation=SoundInstance.Attenuation.NONE;
            relative=true;
            volume=.01F;
            target=gain;
        }
        @Override public void tick(){
            volume+=Math.clamp(target-volume,-.025F,.025F);
            if(volume<=0)stop();
        }
    }
    private static final class Channel {
        final String name;
        final Path file;
        final SoundSource source;
        int percent,cursor,age,retry;
        List<Identifier> playlist=List.of();
        Stream sound;
        Channel(String name,String setting,int initial,SoundSource source){
            this.name=name;
            this.source=source;
            file=FabricLoader.getInstance().getConfigDir().resolve("crafttheages-tavern-"+setting+".txt");
            percent=initial;
            try{
                if(Files.isRegularFile(file))percent=Math.clamp(Integer.parseInt(Files.readString(file).strip()),0,100);
            }catch(java.io.IOException|NumberFormatException e){LOG.log(System.Logger.Level.WARNING,name,e);}
        }
        Component label(){return Component.literal(name+"   "+percent+"%");}
        AbstractSliderButton slider(int x,int y,int w,int h){
            return new AbstractSliderButton(x,y,w,h,label(),percent/100.0){
                protected void updateMessage(){setMessage(label());}
                protected void applyValue(){
                    int next=(int)Math.round(value*100);
                    if(next==percent)return;
                    percent=next;
                    try{Files.writeString(file,""+percent);}
                    catch(java.io.IOException e){LOG.log(System.Logger.Level.WARNING,name,e);}
                }
            };
        }
        void reset(SoundManager manager){
            if(sound!=null)manager.stop(sound);
            sound=null;playlist=List.of();retry=0;
        }
        void tick(Minecraft mc,List<Identifier> tracks,float roomGain){
            var manager=mc.getSoundManager();
            float target=roomGain*percent/100f;
            if(sound!=null){
                sound.target=tracks==playlist?target:0;
                if(++age<10||manager.isActive(sound))return;
                if(age<30&&sound.target>0)retry=100;
                sound=null;
            }
            if(playlist!=tracks){
                playlist=tracks;
                cursor=tracks.isEmpty()?0:java.util.concurrent.ThreadLocalRandom.current().nextInt(tracks.size());
                retry=0;
            }
            if(target<=0||tracks.isEmpty()||mc.isPaused())return;
            if(retry>0){retry--;return;}
            sound=new Stream(tracks.get(cursor),source,target);
            cursor=(cursor+1)%tracks.size();
            age=0;
            manager.play(sound);
        }
    }
    static void register(){
        TavernVolume.slider=MUSIC::slider;
        TavernVolume.ambience=CROWD::slider;
        TavernAmbienceClient.register();
        var loader=ResourceLoader.get(PackType.CLIENT_RESOURCES);
        var index=Identifier.parse("crafttheages:tavern_playlists");
        loader.registerReloadListener(index,(ResourceManagerReloadListener)resources->dirty=true);
        loader.addListenerOrdering(net.fabricmc.fabric.api.resource.v1.reloader.ResourceReloaderKeys.Client.SOUNDS,index);
        ClientTickEvents.END_CLIENT_TICK.register(TavernMusic::tick);
    }
    static float ambientGain(){return CROWD.percent/100f;}
    static int size(){return MUSIC.playlist.size();}
    static boolean playing(){return MUSIC.sound!=null&&Minecraft.getInstance().getSoundManager().isActive(MUSIC.sound);}
    private static List<Identifier> load(Minecraft mc,String index){
        var resource=mc.getResourceManager().getResource(Identifier.parse("crafttheages:"+index+".json"));
        if(resource.isEmpty())return List.of();
        try(var reader=resource.get().openAsReader()){
            var ids=new Gson().fromJson(reader,String[].class);
            return Arrays.stream(ids).map(Identifier::tryParse).filter(id->id!=null&&id.getNamespace().equals("crafttheages")
                &&id.getPath().startsWith("tavern.")&&mc.getSoundManager().getSoundEvent(id)!=null).limit(4096).toList();
        }catch(Exception e){
            LOG.log(System.Logger.Level.WARNING,"Invalid playlist "+index,e);
            return List.of();
        }
    }
    private static List<Identifier> tracks(int style){
        if(style==0&&!alehouse.isEmpty())return alehouse;
        if(style==3&&!gamesHall.isEmpty())return gamesHall;
        return shared;
    }
    // Discs start at the beginning of their own mix, with no fallback or room ambience.
    static List<Identifier> discTracks(Minecraft mc,String mix){
        return switch(mix){
            case "tavern" -> dirty?load(mc,"tavern"):shared;
            case "tavern.alehouse" -> dirty?load(mc,"tavern_alehouse"):alehouse;
            case "tavern.games_hall" -> dirty?load(mc,"tavern_games_hall"):gamesHall;
            default -> List.of();
        };
    }
    public static int preview(){return preview;}
    public static void preview(int style){
        var mc=Minecraft.getInstance();
        if(mc.level!=null||preview==style)return;
        preview=style;
        if(style<0){
            MUSIC.reset(mc.getSoundManager());
            CROWD.reset(mc.getSoundManager());
        }
    }
    public static String status(){
        var mc=Minecraft.getInstance();
        int style=mc.player==null?preview:mc.player.getAttachedOrElse(Taverns.STYLE,-1);
        if(shared.isEmpty()&&crowd.isEmpty()&&alehouse.isEmpty()&&gamesHall.isEmpty())return "No local pack. Sync Craft The Ages over LAN.";
        if(style<0)return mc.level==null?"Preview a mix. Select it again to stop.":"Enter an open tavern to hear the mix.";
        var list=tracks(style);
        String music=list.isEmpty()?"No music":list==alehouse?"Alehouse":list==gamesHall?"Games Hall":"Shared music";
        if(list==shared)return music+"   /   No added crowd";
        return music+(crowd.isEmpty()?"   /   No crowd track":"   /   Crowd ambience");
    }
    private static void tick(Minecraft mc){
        if(mc.gui.overlay()!=null)return;
        if(dirty||mc.level!=previous){
            MUSIC.reset(mc.getSoundManager());
            CROWD.reset(mc.getSoundManager());
            previous=mc.level;
            if(mc.level!=null)preview=-1;
            if(dirty){
                shared=load(mc,"tavern");
                alehouse=load(mc,"tavern_alehouse");
                gamesHall=load(mc,"tavern_games_hall");
                crowd=load(mc,"tavern_ambient");
                dirty=false;
            }
        }
        if(mc.player==null&&preview<0)return;
        int style=mc.player==null?preview:mc.player.getAttachedOrElse(Taverns.STYLE,-1);
        float gain=mc.player==null?1f:mc.player.getAttachedOrElse(Taverns.MUSIC,0)/100f;
        var selected=tracks(style);
        MUSIC.tick(mc,selected,gain);
        // The original mix already includes the sounds of a tavern.
        CROWD.tick(mc,crowd,selected==shared?0:gain);
    }
    private TavernMusic(){}
}
