package ages.town;

import net.minecraft.commands.Commands;
import net.minecraft.server.level.*;
import net.minecraft.world.clock.WorldClocks;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;

final class DesignClock {
    private DesignClock(){}
    static final AttachmentType<Integer> SPEED=AttachmentRegistry.<Integer>builder()
        .syncWith(ByteBufCodecs.VAR_INT,AttachmentSyncPredicate.all())
        .buildAndRegister(Identifier.parse("crafttheages:clock_speed"));
    static void register(){ages.Ages.clockSpeed=DesignClock::speed;}
    private static int speed(ServerLevel w){
        // Keep the F7 setting intact. Match deadlines use game ticks and keep running.
        if(Games.allPlaying(w.getServer().getPlayerList().getPlayers()))return 0;
        return w.getAttachedOrElse(SPEED,1);
    }
    static int run(ServerPlayer p,String[] args){
        if(!Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack())
            ||!(p.isCreative()||p.isSpectator())){
            Law.tell(p,"Time controls require Creative or Spectator and command permissions.");return 0;
        }
        if(args.length!=3)return 0;
        var w=p.level();
        var clock=w.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        int value;
        try{value=Integer.parseInt(args[2]);}catch(NumberFormatException bad){return 0;}
        long now=w.getOverworldClockTime();
        switch(args[1]){
            case "set" -> {
                if(value<0||value>=24000)return 0;
                w.clockManager().setTotalTicks(clock,now-Math.floorMod(now,24000)+value);
            }
            case "step" -> {
                if(Math.abs((long)value)!=250&&Math.abs((long)value)!=1000)return 0;
                w.clockManager().setTotalTicks(clock,Math.max(0,now+value));
            }
            case "speed" -> {
                if(value!=0&&value!=1&&value!=2&&value!=5&&value!=10)return 0;
                var overworld=w.getServer().overworld();
                overworld.setAttached(SPEED,value);
                ages.Ages.updateClock(overworld);
            }
            default -> {return 0;}
        }
        return 1;
    }
}
