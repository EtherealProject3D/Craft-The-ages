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

final class WagonRenderer extends EntityRenderer<Wagon,WagonRenderer.State> {
    private static final BlockDisplayContext CONTEXT=BlockDisplayContext.create();
    private final BlockModelResolver models;
    static final class State extends EntityRenderState {
        final BlockModelRenderState oak=new BlockModelRenderState(),panel=new BlockModelRenderState();
        final BlockModelRenderState rim=new BlockModelRenderState(),cargo=new BlockModelRenderState();
        float yaw,angle;
    }
    WagonRenderer(EntityRendererProvider.Context context){super(context);models=context.getBlockModelResolver();}
    @Override public State createRenderState(){return new State();}
    @Override protected AABB getBoundingBoxForCulling(Wagon e,float partial){return e.getBoundingBox().inflate(6);}
    @Override public void extractRenderState(Wagon e,State s,float partial){
        super.extractRenderState(e,s,partial);
        s.yaw=e.getYRot();
        s.angle=e.rolling;
        models.update(s.oak,SPRUCE_PLANKS.defaultBlockState(),CONTEXT);
        models.update(s.panel,WOOL.white().defaultBlockState(),CONTEXT);
        models.update(s.rim,DARK_OAK_LOG.defaultBlockState(),CONTEXT);
        models.update(s.cargo,BARREL.defaultBlockState(),CONTEXT);
    }
    @Override public void submit(State s,PoseStack stack,SubmitNodeCollector queue,CameraRenderState camera){
        stack.pushPose();
        stack.rotate(Axis.YP.rotationDegrees(-s.yaw));
        part(s,stack,queue,s.oak,0,.60f,0,1.43f,.20f,2.25f);
        part(s,stack,queue,s.cargo,0,1,0,.8f,.72f,.8f);
        for(int side:new int[]{-1,1}){
            part(s,stack,queue,s.oak,side*.67f,.93f,0,.13f,.56f,2.23f);
            part(s,stack,queue,s.rim,side*.49f,.72f,1.45f,.085f,.10f,1.78f);
            part(s,stack,queue,s.panel,side*.69f,1.43f,0,.1f,.54f,2.18f);
            part(s,stack,queue,s.panel,side*.55f,1.79f,0,.35f,.18f,2.18f);
            for(int end:new int[]{-1,1}){
                part(s,stack,queue,s.rim,side*.65f,1.04f,end*1.07f,.14f,.89f,.14f);
                stack.pushPose();
                stack.translate(side*.82f,.44f,end*.72f);
                stack.rotate(Axis.XP.rotationDegrees(s.angle));
                for(int i=0;i<12;i++){
                    part(s,stack,queue,s.rim,0,.40f,0,.135f,.09f,.224f);
                    if(i%2==0)part(s,stack,queue,s.oak,0,.19f,0,.09f,.4f,.054f);
                    stack.rotate(Axis.XP.rotationDegrees(30));
                }
                part(s,stack,queue,s.rim,0,0,0,.22f,.16f,.16f);
                stack.popPose();
            }
        }
        part(s,stack,queue,s.panel,0,1.94f,0,.85f,.16f,2.18f);
        stack.popPose();
    }
    private void part(State s,PoseStack stack,SubmitNodeCollector queue,BlockModelRenderState model,
                      float x,float y,float z,float width,float height,float depth){
        stack.pushPose();
        stack.translate(x-width/2,y-height/2,z-depth/2);
        stack.scale(width,height,depth);
        model.submit(stack,queue,s.lightCoords,OverlayTexture.NO_OVERLAY,0);
        stack.popPose();
    }
}
