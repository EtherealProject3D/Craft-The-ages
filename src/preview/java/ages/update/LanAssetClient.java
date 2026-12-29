package ages.update;

import java.io.*;
import java.nio.file.Files;
import java.util.BitSet;
import java.util.concurrent.*;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import static ages.update.LanAssets.*;

/** Download into a private staging directory off the render thread, then reload in place. */
final class LanAssetClient implements LanAssetInstall.Source {
    private static final System.Logger LOG=System.getLogger("crafttheages");
    private static LanAssetClient current;
    private final Minecraft mc;
    private final ClientPacketListener host;
    private final BlockingQueue<byte[]> incoming=new ArrayBlockingQueue<>(1);
    private volatile boolean closed;
    private long received,total,lastProgress;
    private boolean requested;

    static void register(){
        ClientPlayNetworking.registerGlobalReceiver(Offer.TYPE,(offer,context)->{
            var host=context.player().connection;
            if(current!=null||host!=context.client().getConnection()||Files.exists(MANUAL)
                    ||!local(host.getConnection().getRemoteAddress())||!ClientPlayNetworking.canSend(Pull.TYPE))return;
            current=new LanAssetClient(context.client(),host);
            var transfer=current;
            Thread.ofVirtual().start(()->transfer.receive(BitSet.valueOf(offer.files())));
        });
        ClientPlayNetworking.registerGlobalReceiver(Data.TYPE,(data,context)->{
            if(current==null||current.host!=context.player().connection||current.closed)return;
            if(!current.requested||!current.incoming.offer(data.bytes()))current.cancel();
            current.requested=false;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((host,client)->{
            if(current!=null&&current.host==host){
                current.cancel();
                current=null;
            }
        });
    }

    private LanAssetClient(Minecraft mc,ClientPacketListener host){this.mc=mc;this.host=host;}
    private void cancel(){closed=true;incoming.offer(new byte[0]);}
    private boolean connected(){return mc.getConnection()==host&&mc.player!=null;}
    @Override public void check()throws IOException{
        if(closed||!host.getConnection().isConnected())throw new IOException("LAN transfer interrupted");
    }
    private void message(String text){
        if(connected())mc.player.sendSystemMessage(Component.literal("Craft the Ages • "+text));
    }
    @Override public void begin(long bytes){
        total=bytes;
        mc.execute(()->message("Downloading "+Math.ceilDiv(bytes,1_000_000)+" MB of LAN packs. You can keep playing."));
    }
    @Override public InputStream open(int index)throws IOException{
        byte[] file=new byte[(int)AssetCatalog.entries().get(index).size()];
        for(int offset=0;offset<file.length;){
            check();
            mc.execute(()->{
                if(!connected()||closed){cancel();return;}
                requested=true;
                ClientPlayNetworking.send(new Pull(index));
            });
            byte[] part;
            try{part=incoming.poll(60,TimeUnit.SECONDS);}
            catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException(e);}
            if(part==null||part.length!=Math.min(file.length-offset,CHUNK))throw new IOException("Incomplete LAN download");
            System.arraycopy(part,0,file,offset,part.length);
            offset+=part.length;
            received+=part.length;
            if(lastProgress==0||System.nanoTime()-lastProgress>=TimeUnit.SECONDS.toNanos(2)){
                long percent=received*100/total;
                mc.execute(()->{
                    if(connected())mc.player.sendOverlayMessage(Component.literal("LAN packs   "+percent+"%"));
                });
                lastProgress=System.nanoTime();
            }
        }
        return new ByteArrayInputStream(file);
    }
    private void receive(BitSet offered){
        try{
            var result=LanAssetInstall.receive(ROOT,offered,this);
            mc.execute(()->activate(result));
        }catch(Exception ex){
            if(!closed){
                LOG.log(System.Logger.Level.WARNING,"LAN pack download failed",ex);
                mc.execute(()->message("Pack sync failed. Rejoin or use Sync packs over LAN from settings."));
            }
        }finally{
            closed=true;
            mc.execute(()->{if(connected())ClientPlayNetworking.send(new Pull(FINISH));});
        }
    }
    private void activate(LanAssetInstall.Result result){
        if(!connected())return; // Keep the startup marker if the guest left during installation.
        try{
            var pending=result.shared()&&result.changed()>0?ProfileUpdate.pendingPack(ROOT):null;
            PackSelection.activate(mc,result).whenCompleteAsync((unused,error)->{
                if(error!=null){failed(error);return;}
                if(result.changed()==0)return;
                if(pending!=null){
                    try{Files.deleteIfExists(pending);}
                    catch(IOException ex){LOG.log(System.Logger.Level.WARNING,"LAN pack activation marker",ex);}
                }
                message("Verified "+result.changed()+" LAN files."+(result.shared()?" Craft The Ages is enabled.":""));
            },mc);
        }catch(Exception ex){failed(ex);}
    }
    private void failed(Throwable error){
        LOG.log(System.Logger.Level.WARNING,"Could not reload LAN packs",error);
        message("Packs downloaded. Restart Minecraft and check Resource Packs.");
    }
}
