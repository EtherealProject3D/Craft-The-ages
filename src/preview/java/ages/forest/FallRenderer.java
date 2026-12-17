package ages.forest;

import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.*;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;

public final class FallRenderer extends EntityRenderer<FallingTree,FallRenderer.State> {
    private static final BlockDisplayContext CONTEXT=BlockDisplayContext.create();
    private final BlockModelResolver models;
    private record Piece(int x,int y,int z,boolean leaf,BlockModelRenderState model){}
    static final class State extends EntityRenderState {
        String data="";
        List<Piece> parts=List.of();
        float angle,progress;
        Axis axis;
    }
    public static void register(){EntityRendererRegistry.register(FallingTree.TYPE,FallRenderer::new);}
    private FallRenderer(EntityRendererProvider.Context c){super(c);models=c.getBlockModelResolver();}
    @Override public State createRenderState(){return new State();}
    @Override protected AABB getBoundingBoxForCulling(FallingTree e,float partial){return e.getBoundingBox().inflate(23);}
    @Override public void extractRenderState(FallingTree e,State s,float partial){
        super.extractRenderState(e,s,partial);
        var data=e.getEntityData();
        var raw=data.get(FallingTree.PIECES);
        if(!raw.equals(s.data)){
            s.data=raw;
            var pieces=new ArrayList<Piece>();
            var cache=new HashMap<Integer,BlockModelRenderState>();
            for(var line:raw.split(";")){
                if(line.isEmpty())continue;
                var a=line.split(",");
                int id=Integer.parseInt(a[3]);
                var block=Block.stateById(id);
                var model=cache.computeIfAbsent(id,key->{
                    var m=new BlockModelRenderState();
                    models.update(m,block,CONTEXT);
                    return m;
                });
                pieces.add(new Piece(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]),
                    block.getBlock() instanceof LeavesBlock,model));
            }
            s.parts=pieces;
        }
        s.axis=switch(data.get(FallingTree.DIR)){
            case NORTH->Axis.XN;case SOUTH->Axis.XP;case WEST->Axis.ZP;default->Axis.ZN;
        };
        s.progress=Math.min(1,(e.tickCount+partial)/FallingTree.DURATION);
        s.angle=s.progress*s.progress*data.get(FallingTree.TILT);
    }
    @Override public void submit(State s,PoseStack stack,SubmitNodeCollector queue,CameraRenderState camera){
        stack.pushPose();
        stack.rotate(s.axis.rotation(s.angle));
        for(var p:s.parts){
            if(p.leaf&&s.progress>.84f)continue;
            stack.pushPose();
            stack.translate(p.x-.5f,p.y-1+s.progress*.5f,p.z-.5f);
            p.model.submit(stack,queue,s.lightCoords,OverlayTexture.NO_OVERLAY,0);
            stack.popPose();
        }
        stack.popPose();
    }
}
