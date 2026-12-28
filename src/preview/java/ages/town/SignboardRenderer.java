package ages.town;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

final class SignboardRenderer implements BlockEntityRenderer<Signboard,SignboardRenderer.Letters> {
    static void register(){BlockEntityRendererRegistry.register(Signboard.TYPE,c->new SignboardRenderer());}
    static final class Letters extends BlockEntityRenderState { String top,bottom,id;float yaw; }
    public Letters createRenderState(){return new Letters();}
    @Override public void extractRenderState(Signboard board,Letters state,float partial,Vec3 camera,CrumblingOverlay cracks){
        BlockEntityRenderer.super.extractRenderState(board,state,partial,camera,cracks);
        state.id=ages.Decor.id(board.getBlockState());
        state.top=board.first;state.bottom=board.second;
        state.yaw=180-board.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
    }
    @Override public void submit(Letters s,PoseStack stack,SubmitNodeCollector out,CameraRenderState camera){
        if(s.top.isEmpty()&&s.bottom.isEmpty())return;
        stack.pushPose();
        stack.translate(.5,0,.5);
        stack.rotate(Axis.YP.rotationDegrees(s.yaw));
        switch(s.id){
            case "guild_brass","guild_parchment","guild_plaque" ->
                face(s,stack,out,0,8,5.4f,180,14,s.id.equals("guild_plaque")?0xffffedbf:0xff311904);
            case "guild_waypost" -> face(s,stack,out,0,10,-2.6f,180,14,0xffffedbf);
            default -> {
                face(s,stack,out,-1.7f,3.25f,-3,-90,17,0xffffe3ae);
                face(s,stack,out,1.7f,3.25f,-3,90,17,0xffffe3ae);
            }
        }
        stack.popPose();
    }
    private void face(Letters s,PoseStack stack,SubmitNodeCollector out,float x,float y,float z,float angle,int width,int color){
        var font=net.minecraft.client.Minecraft.getInstance().font;
        stack.pushPose();
        stack.translate(x/16,y/16,z/16);
        stack.rotate(Axis.YP.rotationDegrees(angle));
        for(int i=0;i<2;i++){
            var line=Component.literal(i==0?s.top:s.bottom).getVisualOrderText();
            int pixels=font.width(line);
            if(pixels==0)continue;
            float scale=Math.min(i==0?.31f:.245f,(float)width/pixels)/16;
            stack.pushPose();
            stack.translate(0,s.bottom.isEmpty()?0:i==0?.084:-.084,0);
            stack.scale(scale,-scale,scale);
            out.submitText(stack,-pixels/2f,-4,line,false,Font.DisplayMode.NORMAL,s.lightCoords,color,0,0);
            stack.popPose();
        }
        stack.popPose();
    }
}
