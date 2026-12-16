package ages.town;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

final class WildRenderer extends MobRenderer<Beast,WildRenderer.Pose,WildRenderer.Body> {
    private static final Identifier FUR=Identifier.parse("crafttheages:textures/entity/wildlife.png");
    static final class Pose extends LivingEntityRenderState {boolean stag;float phase;}
    WildRenderer(EntityRendererProvider.Context c,EntityType<Beast> t){
        super(c,new Body(t),t==Wildlife.BEAR?0.8f:0.54f);
    }
    @Override public Pose createRenderState(){return new Pose();}
    @Override public Identifier getTextureLocation(Pose pose){return FUR;}
    @Override public void extractRenderState(Beast b,Pose p,float partial){
        super.extractRenderState(b,p,partial);
        p.phase=b.getId()*0.61f;
        p.stag=(b.getUUID().getLeastSignificantBits()&1)==0;
    }

    static final class Body extends EntityModel<Pose>{
        private final ModelPart head,tail,rack;
        private final ModelPart[] legs=new ModelPart[4];
        private static final int CREAM=0,DARK=16,TAN=32,BLACK=48,ROSE=64,BROWN=80,IVORY=96;
        private static CubeListBuilder fur(int row){return CubeListBuilder.create().texOffs(0,row);}
        private static CubeListBuilder color(CubeListBuilder b,int band){return b.texOffs(88,band);}
        private static ModelPart build(EntityType<Beast> type){
            boolean deer=type==Wildlife.DEER,bear=type==Wildlife.BEAR;
            int row=deer?0:bear?40:80;
            var mesh=new MeshDefinition();
            var root=mesh.getRoot();
            int hip=deer?12:bear?14:17,thick=deer?3:bear?6:4;
            int width=deer?8:bear?16:11,depth=deer?16:bear?22:16,height=deer?8:bear?13:9;
            int y=hip-height+2;
            var trunk=fur(row).addBox(-width/2f,y,-depth/2f,width,height,depth);
            if(deer){
                color(trunk,CREAM).addBox(-3,y+6,-7,6,2.3f,12);
                for(int s:new int[]{-1,1})for(int i=0;i<3;i++)
                    color(trunk,TAN).addBox(s*4-0.25f,y+2+i%2,i*2,0.5f,1,1);
                trunk.texOffs(22,row).addBox(-3,-2,-9,6,11,6);
                color(trunk,CREAM).addBox(-2,0,-9.25f,4,6,1);
            }else if(bear){
                trunk.texOffs(0,row).addBox(-7,y-2,-10,14,6,11);
                color(trunk,TAN).addBox(-4,y+5,-11.25f,8,3,1);
            }else color(trunk,DARK).addBox(-2,y-1,-7,4,2,12);
            root.addOrReplaceChild("body",trunk,PartPose.ZERO);
            int size=deer?6:bear?10:8;
            var skull=fur(row).addBox(-size/2f,-size/2f,-size+2,size,size,size);
            color(skull,deer?TAN:bear?BROWN:DARK).addBox(-size/2f+1,0,-size-2,size-2,3,5);
            color(skull,bear||deer?BLACK:ROSE).addBox(-size/2f+1.5f,0,-size-2.5f,size-3,2,1);
            for(int s:new int[]{-1,1}){
                color(skull,BLACK).addBox(s*(size/2f-0.6f)-0.75f,-1.5f,1.6f-size,1.5f,1.5f,1.75f);
                color(skull,bear?DARK:BROWN).addBox(s*size/2f-1.5f,-size/2f-(deer?3:2),-1,3,deer?4:3,2);
                color(skull,deer?CREAM:ROSE).addBox(s*size/2f-0.65f,-size/2f-1.5f,-1.2f,1.3f,1.8f,1);
                if(!deer&&!bear)color(skull,IVORY).addBox(s*3-0.5f,-0.25f,-9,1,3,1);
            }
            var face=root.addOrReplaceChild("face",skull,PartPose.offset(0,deer?-1:bear?6:13,-depth/2f));
            if(deer){
                var antlers=CubeListBuilder.create();
                for(int s:new int[]{-1,1}){
                    color(antlers,IVORY).addBox(s*1.5f-0.5f,-6,-2,1,4,1);
                    color(antlers,IVORY).addBox(s<0?-5:1,-6,-2,4,1,1);
                    color(antlers,IVORY).addBox(s*4.5f-0.5f,-10,-2,1,4,1);
                    color(antlers,IVORY).addBox(s*2.5f-0.5f,-8,-2,1,2,1);
                }
                face.addOrReplaceChild("rack",antlers,PartPose.ZERO);
            }
            for(int i=0;i<4;i++){
                int h=24-hip;
                var leg=fur(row).addBox(-thick/2f,-1,-thick/2f,thick,h-1,thick);
                color(leg,DARK).addBox(-thick/2f,h-2,-thick/2f-0.5f,thick,2,thick+0.5f);
                root.addOrReplaceChild("leg"+i,leg,PartPose.offset((i%2==0?1:-1)*(width-thick)/2f,hip,(i<2?1:-1)*(depth/2f-3)));
            }
            root.addOrReplaceChild("tail",color(CubeListBuilder.create(),deer?CREAM:DARK)
                .addBox(-1,0,0,2,bear?2:4,2),PartPose.offset(0,y+1,depth/2f));
            return LayerDefinition.create(mesh,128,128).bakeRoot();
        }
        Body(EntityType<Beast> type){
            super(build(type));
            head=root().getChild("face");
            rack=type==Wildlife.DEER?head.getChild("rack"):null;
            tail=root().getChild("tail");
            for(int i=0;i<4;i++)legs[i]=root().getChild("leg"+i);
        }
        @Override public void setupAnim(Pose p){
            super.setupAnim(p);
            float step=(float)Math.cos(p.walkAnimationPos*0.67f)*Math.min(1,p.walkAnimationSpeed);
            for(int i=0;i<4;i++)legs[i].xRot=i==0||i==3?step:-step;
            float t=p.ageInTicks+p.phase;
            head.xRot=p.xRot*0.0174533f+Math.max(0,(float)Math.sin(t*0.052f)-0.6f)*(1-Math.min(1,p.walkAnimationSpeed));
            head.yRot=p.yRot*0.0174533f;
            tail.zRot=(float)Math.sin(t*0.18f)*0.26f;
            if(rack!=null)rack.visible=p.stag;
        }
    }
}
