package ages;

import java.util.*;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.PushReaction;

final class Woodshop {
    private record Board(String species,Item square,Item round,Item planks){}
    private static final Map<Item,Board> woods=new HashMap<>();

    private static Item bind(String name,Block block){
        var key=ResourceKey.create(Registries.ITEM,Ages.id(name));
        var item=Registry.register(BuiltInRegistries.ITEM,key,new BlockItem(block,
            new Item.Properties().setId(key).useBlockDescriptionPrefix()));
        Ages.ITEMS.put(name,item);
        return item;
    }

    static void register(){
        var bench=Ages.block("chopping_block",p->new Block(p.strength(2).sound(SoundType.WOOD)));
        bind("chopping_block",bench);
        for(String wood:"oak spruce birch poplar acacia jungle dark_oak pale_oak mangrove cherry".split(" ")){
            var square=BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(wood+"_log"));
            String name=wood+"_round_log";
            var round=bind(name,Ages.block(name,p->new RotatedPillarBlock(p.strength(2).sound(SoundType.WOOD)
                .pushReaction(PushReaction.PUSH_PULL).ignitedByLava())));
            var board=new Board(wood,square,round,Processing.PLANKS.get(wood+"_log"));
            woods.put(square,board);
            woods.put(round,board);
        }
        UseBlockCallback.EVENT.register((player,world,hand,hit)->{
            var pos=hit.getBlockPos();
            if(hand!=InteractionHand.MAIN_HAND||player.isSpectator()||!world.getBlockState(pos).is(bench))
                return InteractionResult.PASS;
            var stock=player.getMainHandItem();
            var tool=player.getOffhandItem();
            var wood=woods.get(stock.getItem());
            boolean branch=stock.is(Camping.cutBranch);
            if(!branch&&wood==null)return InteractionResult.PASS;
            if(!tool.is(ItemTags.AXES)||(branch?Camping.basic(tool)&&!Camping.flint(tool):
                    !Camping.canCut(tool,wood.species()+"_log")))return InteractionResult.FAIL;
            if(player instanceof ServerPlayer p){
                if(!p.mayBuild()||!p.isCreative()&&Camping.protectedSite.test(p,pos))return InteractionResult.FAIL;
                var result=branch?new ItemStack(Items.OAK_PLANKS,3):
                    player.isShiftKeyDown()?new ItemStack(stock.is(wood.square())?wood.round():wood.square()):
                    new ItemStack(wood.planks(),6);
                if(!p.isCreative()){
                    stock.shrink(1);
                    tool.hurtAndBreak(1,p,InteractionHand.OFF_HAND);
                }
                p.getInventory().placeItemBackInInventory(result,net.minecraft.util.Prediction.SERVER_ONLY);
                world.playSound(null,pos,SoundEvents.AXE_STRIP.value(),SoundSource.BLOCKS,1,.8f);
            }
            return InteractionResult.SUCCESS;
        });
    }
    private Woodshop(){}
}
