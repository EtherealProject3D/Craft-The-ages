package ages.update;

import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class VersionCheck {
    static final Identifier CHANNEL=Identifier.parse("crafttheages:preview_version");
    static final String VERSION=FabricLoader.getInstance().getModContainer("crafttheages").orElseThrow()
        .getMetadata().getVersion().getFriendlyString();
    static FriendlyByteBuf packet(){return new FriendlyByteBuf(Unpooled.buffer()).writeUtf(VERSION);}
    public static boolean accepts(boolean understood,FriendlyByteBuf in){
        if(!understood||in==null||!in.isReadable()||in.readableBytes()>100)return false;
        try{return VERSION.equals(in.readUtf(96))&&!in.isReadable();}
        catch(io.netty.handler.codec.DecoderException|IndexOutOfBoundsException invalid){return false;}
    }
    public static void register(){
        LanAssets.register();
        ServerLoginConnectionEvents.QUERY_START.register((listener,server,sender,sync)->sender.sendPacket(CHANNEL,packet()));
        ServerLoginNetworking.registerGlobalReceiver(CHANNEL,(server,listener,understood,in,sync,sender)->{
            if(!accepts(understood,in))
                listener.disconnect(Component.literal("This world needs Craft the Ages "+VERSION+
                    ". Open Mods > Craft the Ages > Configure > Updates. Both computers need the same build."));
        });
    }
    private VersionCheck(){}
}
