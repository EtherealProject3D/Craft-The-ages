package ages.town;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.*;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import static net.minecraft.world.level.block.Blocks.*;

final class MillRenderer extends EntityRenderer<MillRotor,MillRenderer.State> {
    private static final BlockDisplayContext CONTEXT=BlockDisplayContext.create();
    private final BlockModelResolver models;
    static final class State extends EntityRenderState {
        final BlockModelRenderState oak=new BlockModelRenderState(),panel=new BlockModelRenderState();
        boolean water;
        float yaw,angle;
    }
    MillRenderer(EntityRendererProvider.Context context){super(context);models=context.getBlockModelResolver();}
    @Override public State createRenderState(){return new State();}
    @Override protected AABB getBoundingBoxForCulling(MillRotor e,float partial){return e.getBoundingBox().inflate(6);}
    @Override public void extractRenderState(MillRotor e,State s,float partial){
        super.extractRenderState(e,s,partial);
        s.water=e.getEntityData().get(MillRotor.WATER);
        s.yaw=e.getYRot();
        int period=s.water?480:720;
        s.angle=(Math.floorMod(e.level().getGameTime(),period)+partial)*360f/period;
        models.update(s.oak,DARK_OAK_PLANKS.defaultBlockState(),CONTEXT);
        models.update(s.panel,(s.water?SPRUCE_PLANKS:WOOL.white()).defaultBlockState(),CONTEXT);
    }
    @Override public void submit(State s,PoseStack stack,SubmitNodeCollector queue,CameraRenderState camera){
        stack.pushPose();
        stack.rotate(Axis.YP.rotationDegrees(-s.yaw));
        stack.rotate(Axis.ZP.rotationDegrees(s.angle));
        if(s.water){
            for(int n=0;n<12;n++){
                if(n%2==0)part(s,stack,queue,s.oak,1.26f,0,1.56f,.2f,.38f);
                part(s,stack,queue,s.panel,2,0,.27f,1.09f,.84f);
                part(s,stack,queue,s.oak,2.14f,0,.42f,.12f,.91f);
                stack.rotate(Axis.ZP.rotationDegrees(30));
            }
        }else{
            for(int n=0;n<4;n++){
                part(s,stack,queue,s.oak,2.77f,0,4.7f,.29f,.32f);
                part(s,stack,queue,s.panel,3.42f,.72f,3.2f,1.23f,.12f);
                for(int rib=0;rib<=4;rib++)part(s,stack,queue,s.oak,1.84f+.79f*rib,.74f,.09f,1.37f,.19f);
                stack.rotate(Axis.ZP.rotationDegrees(90));
            }
        }
        stack.popPose();
    }
    private void part(State s,PoseStack stack,SubmitNodeCollector queue,BlockModelRenderState model,
                      float x,float y,float width,float height,float depth){
        stack.pushPose();
        stack.translate(x-width/2,y-height/2,-depth/2);
        stack.scale(width,height,depth);
        model.submit(stack,queue,s.lightCoords,OverlayTexture.NO_OVERLAY,0);
        stack.popPose();
    }
}
