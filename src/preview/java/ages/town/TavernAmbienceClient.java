package ages.town;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

final class TavernAmbienceClient {
    static void register(){
        ClientPlayNetworking.registerGlobalReceiver(TavernAmbience.TYPE,(cue,context)->{
            var sound=cue.sound();
            float volume=sound.getVolume()*TavernMusic.ambientGain();
            if(volume<=0)return;
            var player=context.player();
            player.level().playSeededSound(player,sound.getX(),sound.getY(),sound.getZ(),
                sound.getSound(),sound.getSource(),volume,sound.getPitch(),sound.getSeed());
        });
    }
    private TavernAmbienceClient(){}
}
