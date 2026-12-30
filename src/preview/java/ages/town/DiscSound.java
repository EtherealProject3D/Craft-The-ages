package ages.town;

import it.unimi.dsi.fastutil.floats.FloatConsumer;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.FloatSampleSource;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** One positional sound per jukebox. Vanilla retains and stops it on eject. */
public final class DiscSound extends SimpleSoundInstance {
    private final ResourceProvider resources;
    private final List<Identifier> files;

    private DiscSound(Identifier first,Vec3 pos,ResourceProvider resources,List<Identifier> files){
        super(first,SoundSource.RECORDS,4f,1f,SoundInstance.createUnseededRandom(),false,0,
            SoundInstance.Attenuation.LINEAR,pos.x,pos.y,pos.z,false);
        this.resources=resources;
        this.files=List.copyOf(files);
    }

    public static DiscSound forDisc(SoundEvent event,Vec3 pos){
        String mix=switch(event.location().toString()){
            case "crafttheages:music_disc.tavern" -> "tavern";
            case "crafttheages:music_disc.alehouse" -> "tavern.alehouse";
            case "crafttheages:music_disc.games_hall" -> "tavern.games_hall";
            default -> null;
        };
        if(mix==null)return null;

        var mc=Minecraft.getInstance();
        var allowed=Pattern.compile(Pattern.quote(mix)+"\\.[0-9]{3}");
        var random=SoundInstance.createUnseededRandom();
        var files=new ArrayList<Identifier>();
        var first=SoundManager.INTENTIONALLY_EMPTY_SOUND_LOCATION;
        for(var id:TavernMusic.discTracks(mc,mix)){
            if(!allowed.matcher(id.getPath()).matches())continue;
            var sounds=mc.getSoundManager().getSoundEvent(id);
            if(sounds==null)continue;
            var sound=sounds.getSound(random);
            if(!sound.shouldStream())continue;
            if(files.isEmpty())first=id;
            files.add(sound.getPath());
        }
        if(files.isEmpty()){
            // The jukebox posts its own "Now playing" overlay immediately after this call.
            mc.schedule(()->{
                if(mc.player!=null)mc.player.sendOverlayMessage(Component.literal(
                    "Enable or sync the Craft The Ages resource pack to hear this disc."));
            });
        }
        return new DiscSound(first,pos,mc.getResourceManager(),files);
    }

    @Override public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary library,Identifier path,boolean looping){
        // Defer opening files until the sound channel actually attaches the stream.
        return CompletableFuture.completedFuture(new PlaylistStream(resources,files));
    }

    /** Decode the numbered segments in manifest order without buffering a full mix. */
    public static final class PlaylistStream implements FloatSampleSource {
        private static final System.Logger LOG=System.getLogger("crafttheages");
        private final ResourceProvider resources;
        private final List<Identifier> files;
        private int next;
        private JOrbisAudioStream decoder;
        private InputStream input;
        private AudioFormat format;

        public PlaylistStream(ResourceProvider resources,List<Identifier> files){
            this.resources=resources;
            this.files=List.copyOf(files);
        }

        @Override public AudioFormat getFormat(){
            if(format==null&&!prepare())format=new AudioFormat(44100,16,1,true,false);
            return format;
        }

        private boolean prepare(){
            while(decoder==null&&next<files.size()){
                var file=files.get(next++);
                try{
                    input=resources.open(file);
                    decoder=new JOrbisAudioStream(input);
                    var source=decoder.getFormat();
                    if(source.getChannels()<1||source.getChannels()>2||source.getSampleRate()<=0
                            ||format!=null&&format.getSampleRate()!=source.getSampleRate())
                        throw new IOException("Incompatible disc segment format "+source);
                    if(format==null)format=new AudioFormat(source.getSampleRate(),16,1,true,false);
                }catch(IOException|RuntimeException e){
                    LOG.log(System.Logger.Level.WARNING,"Could not open disc segment "+file,e);
                    closeTrack();
                }
            }
            return decoder!=null;
        }

        @Override public boolean readChunk(FloatConsumer out){
            while(prepare()){
                try{
                    if(decoder.readChunk(decoder.getFormat().getChannels()==2?new Mono(out):out))return true;
                }catch(IOException|RuntimeException e){
                    LOG.log(System.Logger.Level.WARNING,"Could not decode disc segment "+files.get(next-1),e);
                }
                closeTrack();
            }
            return false;
        }

        // OpenAL only positions mono sources. JOrbis emits complete interleaved stereo frames.
        private static final class Mono implements FloatConsumer {
            private final FloatConsumer out;
            private boolean right;
            private float left;
            Mono(FloatConsumer out){this.out=out;}
            @Override public void accept(float sample){
                if(right)out.accept((left+sample)*.5f);
                else left=sample;
                right=!right;
            }
        }

        private void closeTrack(){
            try{
                if(decoder!=null)decoder.close();
                else if(input!=null)input.close(); // A malformed header can fail during construction.
            }catch(IOException e){
                LOG.log(System.Logger.Level.WARNING,"Could not close disc segment",e);
            }finally{
                decoder=null;
                input=null;
            }
        }

        @Override public void close(){
            next=files.size();
            closeTrack();
        }
    }
}
