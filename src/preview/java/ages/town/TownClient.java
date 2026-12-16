package ages.town;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

public final class TownClient implements ClientModInitializer {
    @Override public void onInitializeClient(){
        net.minecraft.client.gui.screens.MenuScreens.register(TownPreview.MARKET,TradeScreen::new);
        ages.JournalClient.supplements.add((player,pages)->{
            for(String entry:player.getAttachedOrElse(Law.NOTICES,java.util.List.of()))
                pages.add(net.minecraft.network.chat.Component.literal(entry));
            for(String entry:player.getAttachedOrElse(Commerce.NOTES,java.util.List.of()))
                pages.add(net.minecraft.network.chat.Component.literal(entry));
        });
        EntityRendererRegistry.register(TownPreview.SEAT,NoopRenderer::new);
        EntityRendererRegistry.register(TownPreview.AGENT,Renderer::new);
        EntityRendererRegistry.register(TownPreview.RESIDENT,Renderer::new);
    }

    private static final class Appearance extends HumanoidRenderState {
        Identifier texture;
    }
    private static final class Person extends HumanoidModel<Appearance>{
        Person(EntityRendererProvider.Context ctx){super(ctx.bakeLayer(ModelLayers.PLAYER));}
        @Override public void setupAnim(Appearance state){
            super.setupAnim(state);
            if(state.isPassenger&&state.isUsingItem){
                var arm=state.mainArm==net.minecraft.world.entity.HumanoidArm.RIGHT?rightArm:leftArm;
                arm.xRot=-1.96f+0.14f*(float)Math.cos(state.ticksUsingItem*0.9);
                arm.yRot=arm==rightArm?-0.46f:0.46f;
            }
        }
    }
    private static final class Renderer extends HumanoidMobRenderer<Resident,Appearance,HumanoidModel<Appearance>>{
        private static final Identifier[] SKINS=java.util.Arrays.stream(Resident.Trade.values())
            .map(role->Identifier.fromNamespaceAndPath("crafttheages","textures/entity/resident/"+
                role.name().toLowerCase(java.util.Locale.ROOT)+".png")).toArray(Identifier[]::new);
        Renderer(EntityRendererProvider.Context context){
            super(context,new Person(context),0.42f);
        }
        @Override public Appearance createRenderState(){return new Appearance();}
        @Override public Identifier getTextureLocation(Appearance state){return state.texture;}
        @Override public void extractRenderState(Resident resident,Appearance state,float partialTick){
            super.extractRenderState(resident,state,partialTick);
            if(Seat.mount(resident.getVehicle())){
                float facing=resident.getVehicle().getYRot();
                float look=net.minecraft.util.Mth.wrapDegrees(state.bodyRot+state.yRot-facing);
                state.bodyRot=facing;
                state.yRot=Math.clamp(look,-55f,55f);
            }
            state.texture=SKINS[resident.trade().ordinal()];
        }
    }
}
