package ages.update;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** One private, pull-only offer per guest. All traffic uses the existing play connection. */
final class LanAssets {
    static final Path ROOT=FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
    static final Path SHARE=ROOT.resolve("config/crafttheages-share-assets");
    static final Path MANUAL=ROOT.resolve("config/crafttheages-manual-assets");
    static final int CHUNK=768*1024;
    static final int FINISH=-1;
    private static final System.Logger LOG=System.getLogger("crafttheages");
    private static final Map<ServerGamePacketListenerImpl,Transfer> guests=new HashMap<>();

    record Offer(byte[] files) implements CustomPacketPayload {
        static final Type<Offer> TYPE=new Type<>(Identifier.parse("crafttheages:asset_offer"));
        @Override public Type<Offer> type(){return TYPE;}
    }
    record Pull(int index) implements CustomPacketPayload {
        static final Type<Pull> TYPE=new Type<>(Identifier.parse("crafttheages:asset_pull"));
        @Override public Type<Pull> type(){return TYPE;}
    }
    record Data(byte[] bytes) implements CustomPacketPayload {
        static final Type<Data> TYPE=new Type<>(Identifier.parse("crafttheages:asset_data"));
        @Override public Type<Data> type(){return TYPE;}
    }

    static boolean local(SocketAddress peer){
        return peer instanceof InetSocketAddress ip&&!ip.isUnresolved()
            &&(ip.getAddress().isSiteLocalAddress()||ip.getAddress().isLoopbackAddress());
    }
    static void register(){
        PayloadTypeRegistry.clientboundPlay().register(Offer.TYPE,ByteBufCodecs.byteArray(64).map(Offer::new,Offer::files));
        PayloadTypeRegistry.serverboundPlay().register(Pull.TYPE,ByteBufCodecs.VAR_INT.map(Pull::new,Pull::index));
        PayloadTypeRegistry.clientboundPlay().register(Data.TYPE,ByteBufCodecs.byteArray(CHUNK).map(Data::new,Data::bytes));
        ServerPlayConnectionEvents.JOIN.register((peer,sender,server)->{
            if(server.isDedicatedServer()||!server.isPublished()||!local(peer.getRemoteAddress())
                    ||!Files.isRegularFile(SHARE,LinkOption.NOFOLLOW_LINKS)
                    ||!ServerPlayNetworking.canSend(peer.player,Offer.TYPE))return;
            var transfer=new Transfer(server,peer);
            guests.put(peer,transfer);
            Thread.ofVirtual().start(transfer::serve);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((peer,server)->{
            var transfer=guests.remove(peer);
            if(transfer!=null)transfer.stop();
        });
        ServerPlayNetworking.registerGlobalReceiver(Pull.TYPE,(request,context)->{
            var transfer=guests.get(context.player().connection);
            if(transfer!=null)transfer.request(request.index());
        });
    }

    private static final class Transfer {
        final MinecraftServer server;
        final ServerGamePacketListenerImpl peer;
        final BlockingQueue<Integer> requests=new ArrayBlockingQueue<>(1);
        volatile boolean stopped;
        boolean waiting;

        Transfer(MinecraftServer server,ServerGamePacketListenerImpl peer){
            this.server=server;
            this.peer=peer;
        }
        void stop(){stopped=true;requests.offer(FINISH);}
        void request(int index){
            if(index<0||!waiting||!requests.offer(index))stop();
            waiting=false;
        }
        // Grant one request per response. Even a slow peer cannot queue a whole pack.
        void send(CustomPacketPayload payload){
            server.execute(()->{
                if(!stopped&&guests.get(peer)==this&&peer.isAcceptingMessages()){
                    waiting=true;
                    ServerPlayNetworking.send(peer.player,payload);
                }
            });
        }
        void serve(){
            try{
                var entries=AssetCatalog.entries();
                var offered=LanAssetInstall.available(ROOT);
                if(stopped||offered.isEmpty())return;
                send(new Offer(offered.toByteArray()));
                int index=-1,offset=0;
                byte[] contents=null;
                while(!stopped){
                    Integer next=requests.poll(90,TimeUnit.SECONDS);
                    if(stopped||next==null||next<0||!offered.get(next))return;
                    if(contents==null){
                        if(next<=index)return;
                        index=next;
                        var entry=entries.get(index);
                        try(var in=Files.newInputStream(ProfileUpdate.checked(ROOT,entry.name()))){
                            contents=in.readNBytes((int)entry.size());
                        }
                        // Never send locally edited bytes if a file changed after the offer.
                        if(!ProfileUpdate.hash(new ByteArrayInputStream(contents)).equals(entry.hash()))
                            throw new IOException("Shared asset changed during transfer");
                        offset=0;
                    }else if(next!=index)return;
                    int end=Math.min(offset+CHUNK,contents.length);
                    send(new Data(Arrays.copyOfRange(contents,offset,end)));
                    offset=end;
                    if(offset==contents.length)contents=null;
                }
            }catch(InterruptedException ex){
                Thread.currentThread().interrupt();
            }catch(IOException ex){
                LOG.log(System.Logger.Level.WARNING,"Could not share LAN packs",ex);
                send(new Data(new byte[0]));
            }finally{
                server.execute(()->guests.remove(peer,this));
            }
        }
    }
    private LanAssets(){}
}
