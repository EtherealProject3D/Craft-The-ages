package ages;

import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class Camping {
    public static java.util.function.BiPredicate<ServerPlayer,BlockPos> protectedSite=(player,pos)->false;
    // Set by the woodland preview only. The metallurgy alpha retains its stone axe.
    public static Item flintHatchet,cutBranch;
    public static boolean flint(ItemStack stack){return flintHatchet!=null&&stack.is(flintHatchet);}
    public static boolean basic(ItemStack axe) {
        return flint(axe)||axe.is(Ages.item("stone_hatchet"))||axe.is(Ages.item("cobblestone_hatchet"))
            ||axe.is(Items.STONE_AXE)||axe.is(Items.WOODEN_AXE);
    }
    public static boolean canCut(ItemStack axe,String wood) {
        if (!axe.is(ItemTags.AXES)||flintHatchet!=null&&basic(axe)) return false;
        if (!basic(axe)&&!axe.is(Items.COPPER_AXE)) return true;
        return wood.matches("(stripped_)?(birch|spruce|poplar|pine|redwood|bamboo)_.*");
    }
    public static java.util.function.BiFunction<BlockState,ItemStack,Boolean> woodRule;
    public static boolean mayHarvest(BlockState state,ItemStack hand){
        if(flintHatchet!=null&&woodRule!=null){
            var allowed=woodRule.apply(state,hand);
            if(allowed!=null)return allowed;
        }
        if(state.is(BlockTags.LOGS)||state.is(Blocks.BAMBOO_BLOCK)||state.is(Blocks.STRIPPED_BAMBOO_BLOCK))
            return canCut(hand,BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());

        return Metals.permits(state,hand);
    }
    static InteractionResult use(Player player,Level level,InteractionHand hand,BlockHitResult hit) {
        if(player.isSpectator()) return InteractionResult.PASS;
        ItemStack stack=player.getItemInHand(hand);
        BlockPos pos=hit.getBlockPos();
        BlockState state=level.getBlockState(pos);
        if(state.is(Blocks.STRAW_BED)&&Ages.CONFIG.shelter()&&!player.isSecondaryUseActive()){
            BlockPos pillow=state.getValue(AbstractBedBlock.PART)==net.minecraft.world.level.block.state.properties.BedPart.HEAD
                ?pos:pos.relative(state.getValue(AbstractBedBlock.FACING));
            if(level instanceof ServerLevel server&&!comfortable(server,pillow)){
                ((ServerPlayer)player).sendOverlayMessage(Component.translatable("message.crafttheages.shelter"));
                return InteractionResult.FAIL;
            }
        }
        if(state.getBlock() instanceof KilnBlock||state.is(BlockTags.ANVIL)||state.is(Metals.BLOCKS.get("copper_anvil"))
            ||state.is(Blocks.ENCHANTING_TABLE)&&player.isSecondaryUseActive()){
            if(level.isClientSide())return InteractionResult.SUCCESS;
            return Workshop.open((ServerPlayer)player,pos,state)?InteractionResult.SUCCESS:InteractionResult.FAIL;
        }
        if(stack.is(Ages.item("hide_tent"))) {
            if(hit.getDirection()!=Direction.UP) return InteractionResult.FAIL;
            if(level instanceof ServerLevel world) {
                if(!Tent.place(world,player,pos.above())) {
                    ((ServerPlayer)player).sendOverlayMessage(Component.translatable("message.crafttheages.space"));
                    return InteractionResult.FAIL;
                }
                stack.consume(1,player);
            }
            return InteractionResult.SUCCESS;
        }
        if(stack.is(Ages.item("fire_starter"))&&CampfireBlock.canLight(state)){
            if(!player.mayBuild()||!level.mayInteract(player,pos)) return InteractionResult.FAIL;
            if(level instanceof ServerLevel server){
                server.setBlockAndUpdate(pos,state.setValue(CampfireBlock.LIT,true));
                server.playSound(null,pos,SoundEvents.FLINTANDSTEEL_USE,SoundSource.BLOCKS,1,1);
                stack.hurtAndBreak(1,player,hand);
                Journal.discover((ServerPlayer)player,4);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
    public static boolean comfortable(Level level,BlockPos bed){
        for(BlockPos pos:BlockPos.betweenClosed(bed.offset(-5,-5,-5),bed.offset(5,5,5)))
            if(pos.distSqr(bed)<=25 && CampfireBlock.isLitCampfire(level.getBlockState(pos))) return true;
        boolean roof=false;
        for(int y=2;y<=6;y++){
            BlockState s=level.getBlockState(bed.above(y));
            if(s.is(Ages.tent)) return true;
            if(s.isFaceSturdy(level,bed.above(y),Direction.DOWN)) roof=true;
        }
        if(!roof) return false;
        int walls=0;
        for(Direction d:Direction.Plane.HORIZONTAL){
            for(int i=1;i<=6;i++){
                BlockPos p=bed.relative(d,i).above();
                if(level.getBlockState(p).isFaceSturdy(level,p,d.getOpposite())){ walls++; break; }
            }
        }
        return walls>=3;
    }
}
