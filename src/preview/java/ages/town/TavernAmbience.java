package ages.town;

import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;

/** Tag only the tavern's own sounds. Listeners share the source and sample seed. */
record TavernAmbience(ClientboundSoundPacket sound) implements CustomPacketPayload {
    static final Type<TavernAmbience> TYPE=new Type<>(Identifier.parse("crafttheages:tavern_ambience"));
    @Override public Type<TavernAmbience> type(){return TYPE;}
    static void register(){
        PayloadTypeRegistry.clientboundPlay().register(TYPE,
            ClientboundSoundPacket.STREAM_CODEC.map(TavernAmbience::new,TavernAmbience::sound));
    }
    static void emit(ServerLevel level,BlockPos pos,SoundEvent event,float volume,float pitch){
        var at=Vec3.atCenterOf(pos);
        var sound=new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(event),
            SoundSource.AMBIENT,at.x,at.y,at.z,volume,pitch,level.getRandom().nextLong());
        var cue=new TavernAmbience(sound);
        for(var player:PlayerLookup.around(level,at,event.getRange(volume)))
            if(ServerPlayNetworking.canSend(player,TYPE))ServerPlayNetworking.send(player,cue);
    }
}
