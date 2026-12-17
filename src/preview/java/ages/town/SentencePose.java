package ages.town;

import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.core.particles.*;
import net.minecraft.world.level.block.Blocks;

// Only opted-in clients change the model. No entity drops, gear changes or
// blocks are needed, and a player outside tracking range never joins a scene.
public final class SentencePose {
    private record Frame(int sample,int left){}
    private static volatile Map<Integer,Frame> current=Map.of();

    static void register(){
        if(!ages.Ages.CONFIG.graphicCapitalPunishment())return;
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.level==null){current=Map.of();return;}
            if(mc.isPaused())return;
            var frames=new HashMap<Integer,Frame>();
            for(var p:mc.level.players()){
                int sample=p.getAttachedOrElse(Law.SCENE,0);
                if(sample==0)continue;
                var old=current.get(p.getId());
                int left=old==null||old.sample!=sample?Math.abs(sample):Math.max(1,old.left-1);
                frames.put(p.getId(),new Frame(sample,left));
                if(sample>0&&left<=20&&(old==null||old.left>20)){
                    var dust=new BlockParticleOption(ParticleTypes.BLOCK,Blocks.REDSTONE_BLOCK.defaultBlockState());
                    for(int i=0;i<30;i++)mc.level.addParticle(dust,p.getX(),p.getY()+1.1,p.getZ()-.75,
                        mc.level.getRandom().nextGaussian()*.14,.16,mc.level.getRandom().nextGaussian()*.14);
                }
            }
            current=Map.copyOf(frames);
        });
    }

    public static void pose(PlayerModel m,int id){
        var f=current.get(id);
        if(f==null)return;
        float progress=Math.clamp((60-f.left)/28f,0,1);
        m.rightArm.xRot=m.leftArm.xRot=.36f;
        if(f.sample>0){
            m.body.xRot=progress*1.28f;
            m.head.y+=progress*7;
            m.head.z-=progress*11;
            m.head.xRot=progress*.65f;
            if(f.left<=20){
                float fall=Math.min(1,(20-f.left)/12f);
                m.head.x+=fall*13;
                m.head.y+=13*fall*fall;
                m.head.z-=fall*3;
                m.head.zRot=fall*3.7f;
            }
        }else{
            float lift=progress*(f.left>20?6:3);
            for(var part:List.of(m.head,m.body,m.leftArm,m.rightArm,m.leftLeg,m.rightLeg)){
                part.y-=lift;
                part.z+=progress*15;
            }
            m.head.xRot=f.left>20?-.28f:.6f;
            m.head.zRot=f.left>20?0:.35f;
            m.leftLeg.xRot=m.rightLeg.xRot=.08f;
        }
    }
    private SentencePose(){}
}
