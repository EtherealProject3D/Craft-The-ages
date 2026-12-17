package ages;

import java.util.*;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;

public class SurvivalTests {
    static ItemStack stack(String name){return new ItemStack(Ages.item(name));}
    static CraftingInput grid(int width,ItemStack... items){
        return CraftingInput.of(width,items.length/width,Arrays.asList(items));
    }
    static ItemStack craft(GameTestHelper h,CraftingInput g){
        var level=h.getLevel();
        return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING,g,level)
            .map(holder->holder.value().assemble(g)).orElse(ItemStack.EMPTY);
    }
    @GameTest public void recipes(GameTestHelper h){
        var s=stack("loose_stone");
        var stick=new ItemStack(Items.STICK);
        var air=ItemStack.EMPTY;
        h.assertTrue(craft(h,grid(2,s,s,stick,air)).is(Items.STONE_PICKAXE),"pickaxe");
        h.assertTrue(craft(h,grid(2,s,air,s,stick)).is(Ages.item("stone_club")),"club");
        boolean woodland=Camping.flintHatchet!=null;
        var old=craft(h,grid(2,s,s,s,stick));
        h.assertTrue(woodland?old.isEmpty():old.is(Items.STONE_AXE),"stone axe progression");
        h.assertTrue(craft(h,grid(1,new ItemStack(Items.BIRCH_LOG))).isEmpty(),"logs need axe");
        var axe=woodland?craft(h,grid(2,new ItemStack(Items.FLINT),stick,air,stick)):old;
        if(woodland){
            var branch=stack("cut_branch");
            h.assertTrue(Camping.flint(axe),"flint hatchet");
            var cobble=new ItemStack(Items.COBBLESTONE);
            h.assertTrue(craft(h,grid(2,cobble,cobble,cobble,stick)).isEmpty(),"retired cobble axe");
            h.assertTrue(Camping.flint(craft(h,grid(2,stick,new ItemStack(Items.FLINT),stick,air))),"mirrored hatchet");
            var last=axe.copy();
            last.setDamageValue(last.getMaxDamage()-1);
            h.assertTrue(new Processing().getRemainingItems(grid(2,last,branch)).get(0).isEmpty(),"last cut breaks hatchet");
            h.assertTrue(craft(h,grid(2,axe,new ItemStack(Items.BIRCH_LOG))).isEmpty(),"no flint log shortcut");
            h.assertTrue(craft(h,grid(3,air,stick,air,stick,stick,stick,branch,branch,branch)).is(Items.CAMPFIRE),"branch fire");
            var plank=craft(h,grid(2,axe,branch));
            h.assertTrue(craft(h,grid(2,branch,branch,plank,new ItemStack(Items.BIRCH_PLANKS))).is(Ages.item("chopping_block")),"mixed chopping block");
            h.assertTrue(plank.is(Items.OAK_PLANKS)&&craft(h,grid(2,plank,plank,plank,plank)).is(Items.CRAFTING_TABLE),"branch bench");
        }
        h.assertTrue(axe.getMaxDamage()==60,"vanilla stone durability");
        h.assertTrue(craft(h,grid(1,s,stick)).is(Items.STONE_SHOVEL),"vanilla shovel");
        h.assertTrue(craft(h,grid(2,s,s,stick,stick)).is(Items.STONE_HOE),"vanilla hoe");
        var g=grid(2,axe,woodland?stack("cut_branch"):new ItemStack(Items.BIRCH_LOG));
        h.assertTrue(craft(h,g).getCount()==2,"stone yield");
        h.assertTrue(new Processing().getRemainingItems(g).get(0).getDamageValue()==1,"wear");
        h.assertTrue(craft(h,grid(2,axe,new ItemStack(Items.OAK_LOG))).isEmpty(),"hardwood");
        h.assertTrue(craft(h,grid(2,new ItemStack(Items.COPPER_AXE),new ItemStack(Items.BIRCH_LOG))).getCount()==4,"copper yield");
        h.succeed();
    }
    @GameTest public void woodenGear(GameTestHelper h){
        var plank=new ItemStack(Items.BIRCH_PLANKS);
        var stick=new ItemStack(Items.STICK);
        var air=ItemStack.EMPTY;
        h.assertTrue(craft(h,grid(3,plank,plank,plank,air,stick,air,air,stick,air)).isEmpty(),"wooden pickaxe");
        h.assertTrue(craft(h,grid(2,plank,plank,plank,stick,air,stick)).isEmpty(),"wooden axe");
        h.assertTrue(craft(h,grid(2,plank,plank,air,stick,air,stick)).isEmpty(),"wooden hoe");
        h.assertTrue(craft(h,grid(1,plank,stick,stick)).isEmpty(),"wooden shovel");
        h.assertTrue(craft(h,grid(1,plank,plank,stick)).isEmpty(),"wooden sword");
        h.assertTrue(craft(h,grid(3,air,air,plank,air,stick,air,stick,air,air)).isEmpty(),"wooden spear");
        h.assertTrue(craft(h,grid(1,plank,plank)).is(Items.STICK),"sticks remain craftable");
        h.assertTrue(craft(h,grid(2,plank,plank,plank,plank)).is(Items.CRAFTING_TABLE),"crafting table");
        h.succeed();
    }
    @GameTest public void processing(GameTestHelper h){
        var knife=stack("flint_knife");
        var cow=stack("cow_carcass");
        h.assertTrue(craft(h,grid(2,cow,knife)).isEmpty(),"requires bench");
        var input=grid(3,cow,ItemStack.EMPTY,knife);
        h.assertTrue(craft(h,input).getCount()==2,"meat");
        var left=new Processing().getRemainingItems(input);
        h.assertTrue(left.get(0).is(Ages.item("cow_hide"))&&left.get(0).getCount()==2,"hides");
        h.assertTrue(left.get(2).getDamageValue()==1,"knife");
        h.succeed();
    }
    @GameTest public void pit(GameTestHelper h){
        var pos=h.absolutePos(new BlockPos(3,2,3));
        var w=h.getLevel();
        for(Direction d:Direction.values()) if(d!=Direction.UP) w.setBlockAndUpdate(pos.relative(d),Blocks.SAND.defaultBlockState());
        w.setBlockAndUpdate(pos,Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT,true));
        h.assertTrue(Camping.comfortable(w,pos.above()),"fire provides warmth");
        w.setBlockAndUpdate(pos.above(),Blocks.SAND.defaultBlockState());
        h.assertTrue(w.getBlockState(pos).is(Ages.pit),"pit started");
        w.removeBlock(pos.above(),false);
        h.assertTrue(w.getBlockState(pos).is(Blocks.CAMPFIRE),"pit interrupted");
        h.assertTrue(!CampfireBlock.isLitCampfire(w.getBlockState(pos)),"interrupted fire is out");
        h.succeed();
    }
    @GameTest(maxTicks=80000) public void relitPit(GameTestHelper h){
        var world=h.getLevel();
        int duration=Ages.CONFIG.pitSeconds()*20;
        int restart=duration/2;
        var pit=h.absolutePos(new BlockPos(2,3,3));
        var control=pit.east(3);
        var fire=Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT,true);
        var sand=Blocks.SAND.defaultBlockState();
        for(var pos:List.of(pit,control)){
            world.setBlockAndUpdate(pos.below(2),Blocks.STONE.defaultBlockState());
            world.setBlockAndUpdate(pos.below(),sand);
            for(var side:Direction.Plane.HORIZONTAL){
                world.setBlockAndUpdate(pos.relative(side).below(),Blocks.STONE.defaultBlockState());
                world.setBlockAndUpdate(pos.relative(side),sand);
            }
            world.setBlockAndUpdate(pos,fire);
            world.setBlockAndUpdate(pos.above(),sand);
            h.assertTrue(world.getBlockState(pos).is(Ages.pit),"sealed pit");
        }
        h.runAtTickTime(restart-3,()->world.removeBlock(pit.above(),false));
        h.runAtTickTime(restart,()->{
            h.assertTrue(world.getBlockState(pit).is(Blocks.CAMPFIRE),"interrupted pit");
            world.setBlockAndUpdate(pit,fire);
            world.setBlockAndUpdate(pit.above(),sand);
        });
        h.runAtTickTime(duration+2,()->{
            h.assertTrue(world.getBlockState(control).is(Ages.pile),"neighbor finishes on time");
            h.assertTrue(world.getBlockState(pit).is(Ages.pit),"old completion ignored");
        });
        h.runAtTickTime(restart+duration-2,()->h.assertTrue(world.getBlockState(pit).is(Ages.pit),"full restart"));
        h.runAtTickTime(restart+duration+2,()->{
            h.assertTrue(world.getBlockState(pit).is(Ages.pile),"new completion fires");
            h.succeed();
        });
    }
    @GameTest(skyAccess=true) public void tent(GameTestHelper h) {
        var w=h.getLevel();
        var player=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setYRot(0);
        var origin=h.absolutePos(new BlockPos(3,2,1));
        for(int x=-2;x<=2;x++)for(int z=0;z<7;z++)
            w.setBlockAndUpdate(origin.offset(x,-1,z),Blocks.DIRT.defaultBlockState());
        var chest=origin.offset(1,0,4);
        w.setBlockAndUpdate(chest,Blocks.CHEST.defaultBlockState());
        h.assertTrue(!Tent.place(w,player,origin),"do not overwrite chest");
        w.removeBlock(chest,false);
        h.assertTrue(!Camping.comfortable(w,origin.offset(1,0,3)),"open air");
        h.assertTrue(Tent.place(w,player,origin),"tent should fit");
        h.assertTrue(Camping.comfortable(w,origin.offset(1,0,3)),"tent gives shelter");
        w.setBlockAndUpdate(chest,Blocks.CHEST.defaultBlockState());
        w.removeBlock(origin.offset(-2,0,0),false);
        for(var p:Tent.PANELS)
            h.assertTrue(!w.getBlockState(origin.offset(p)).is(Ages.tent),"pack up all panels");
        h.assertTrue(w.getBlockState(chest).is(Blocks.CHEST),"leave belongings");
        h.succeed();
    }
    @GameTest public void charcoal(GameTestHelper h) {
        var pos=new BlockPos(3,2,3);
        var world=h.getLevel();
        var abs=h.absolutePos(pos);
        for(Direction d:Direction.values()) h.setBlock(pos.relative(d),Blocks.SAND);
        h.setBlock(pos,Ages.pit);
        world.getBlockState(abs).tick(world,abs,world.getRandom());
        h.assertBlockPresent(Ages.pile,pos);
        world.destroyBlock(abs,true);
        h.assertItemEntityCountIs(Items.CHARCOAL,pos,2,3);
        h.succeed();
    }
    @GameTest public void fireDrops(GameTestHelper h){
        var w=h.getLevel();
        var pos=new BlockPos(3,2,3);
        var p=MetallurgyTests.player(h);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.STONE_SHOVEL));
        for(boolean lit:new boolean[]{true,false}){
            h.setBlock(pos,Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT,lit));
            p.gameMode.destroyBlock(h.absolutePos(pos));
            h.assertItemEntityCountIs(Items.CHARCOAL,pos,2,0);
            h.assertItemEntityCountIs(Items.CAMPFIRE,pos,2,lit?0:1);
        }
        h.setBlock(pos,Ages.pile);
        p.gameMode.destroyBlock(h.absolutePos(pos));
        h.assertItemEntityCountIs(Items.CHARCOAL,pos,2,3);
        h.succeed();
    }
    @GameTest(skyAccess=true) public void sleeping(GameTestHelper h){
        var w=h.getLevel();
        var p=MetallurgyTests.player(h);
        var foot=h.absolutePos(new BlockPos(1,2,3));
        var head=foot.east();
        var bed=Blocks.STRAW_BED.defaultBlockState().setValue(AbstractBedBlock.FACING,Direction.EAST);
        w.setBlockAndUpdate(foot.below(),Blocks.DIRT.defaultBlockState());
        w.setBlockAndUpdate(head.below(),Blocks.DIRT.defaultBlockState());
        w.setBlock(foot,bed,Block.UPDATE_CLIENTS);
        w.setBlockAndUpdate(head,bed.setValue(AbstractBedBlock.PART,net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(foot),Direction.UP,foot,false);
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        var fire=Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT,true);
        h.assertTrue(!Camping.comfortable(w,head),"open air");
        w.setBlockAndUpdate(head.east(6),fire);
        h.assertTrue(!Camping.comfortable(w,head),"six blocks");
        w.setBlockAndUpdate(head.east(5),fire.setValue(CampfireBlock.LIT,false));
        h.assertTrue(!Camping.comfortable(w,head),"unlit");
        w.setBlockAndUpdate(head.east(5),fire);
        h.assertTrue(Camping.use(p,w,hand,hit)==net.minecraft.world.InteractionResult.PASS,"five from pillow");
        ((AbstractBedBlock)Blocks.STRAW_BED).onStopSleeping(w,head);
        h.assertTrue(w.getBlockState(head).is(Blocks.STRAW_BED)&&w.getBlockState(foot).is(Blocks.STRAW_BED),"reusable");
        h.succeed();
    }
    @GameTest public void timing(GameTestHelper h) {
        var config=new Settings(20,10,25,90,true,false,12,0,true);
        h.assertTrue(config.rate(11999)==.5f && config.rate(12000)==1 && config.rate(24000)==.5f,"clock rates");
        h.assertTrue(!Camping.mayHarvest(Blocks.STONE.defaultBlockState(),new ItemStack(Items.STONE_PICKAXE)),"locked stone");
        h.assertTrue(Camping.mayHarvest(Blocks.COPPER_ORE.defaultBlockState(),new ItemStack(Items.STONE_PICKAXE)),"copper");
        h.succeed();
    }
    @GameTest public void gathering(GameTestHelper h) {
        var w=h.getLevel();
        var p=(net.minecraft.server.level.ServerPlayer)h.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var pos=new BlockPos(3,2,3);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.STICK));
        h.setBlock(pos,Blocks.GRAVEL);
        p.gameMode.destroyBlock(h.absolutePos(pos));
        h.assertItemEntityPresent(Ages.item("loose_stone"),pos,2);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        h.setBlock(pos.below(),Blocks.DIRT);
        DoublePlantBlock.placeAt(w,Blocks.TALL_GRASS.defaultBlockState(),h.absolutePos(pos),Block.UPDATE_ALL);
        p.gameMode.destroyBlock(h.absolutePos(pos));
        h.assertItemEntityCountIs(Items.TALL_GRASS,pos,2,1);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.STONE_PICKAXE));
        h.setBlock(pos,Blocks.COPPER_ORE);
        p.gameMode.destroyBlock(h.absolutePos(pos));
        h.assertItemEntityPresent(Items.RAW_COPPER,pos,2);
        h.succeed();
    }
    @GameTest public void animalDrops(GameTestHelper h) {
        var w=h.getLevel();
        var player=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var pos=new BlockPos(3,2,3);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,stack("flint_spear"));
        h.spawn(net.minecraft.world.entity.EntityTypes.SHEEP,pos).hurtServer(w,w.damageSources().playerAttack(player),100f);
        h.assertItemEntityPresent(Ages.item("sheep_carcass"),pos,2);
        h.assertItemEntityNotPresent(Items.MUTTON,pos,2);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,stack("stone_club"));
        h.spawn(net.minecraft.world.entity.EntityTypes.COW,pos).hurtServer(w,w.damageSources().playerAttack(player),100f);
        h.assertItemEntityPresent(Ages.item("damaged_cow_carcass"),pos,2);
        h.succeed();
    }
    @GameTest public void campRecipes(GameTestHelper h){
        var stick=new ItemStack(Items.STICK);
        var log=new ItemStack(Items.BIRCH_LOG);
        var g=new ItemStack(Items.TALL_GRASS);
        var air=ItemStack.EMPTY;
        var b=stack("wool_blanket");
        h.assertTrue(craft(h,grid(3,air,stick,air,stick,stick,stick,log,log,log)).is(Items.CAMPFIRE),"campfire");
        h.assertTrue(craft(h,grid(3,air,b,air,g,g,g,g,g,g)).is(Items.STRAW_BED),"straw bed");
        var wool=new ItemStack(Items.WOOL.white());
        var planks=new ItemStack(Items.BIRCH_PLANKS);
        h.assertTrue(craft(h,grid(3,air,b,air,wool,wool,wool,planks,planks,planks)).is(Items.BED.white()),"bed");
        h.assertTrue(craft(h,grid(3,wool,wool,wool,planks,planks,planks)).isEmpty(),"no bed shortcut");
        h.succeed();
    }
    @GameTest public void fireStarter(GameTestHelper h) {
        var p=(net.minecraft.server.level.ServerPlayer)h.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var w=h.getLevel();
        var pos=new BlockPos(3,2,3);
        h.setBlock(pos.below(),Blocks.DIRT);
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        var abs=h.absolutePos(pos);
        p.setItemInHand(hand,new ItemStack(Items.CAMPFIRE));
        var floor=new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(abs.getX()+.5,abs.getY()+.5,abs.getZ()+.5),Direction.UP,abs.below(),false);
        var ctx=new net.minecraft.world.item.context.UseOnContext(p,hand,floor);
        p.getMainHandItem().useOn(ctx);
        h.assertBlockPresent(Blocks.CAMPFIRE,pos);
        h.assertBlockProperty(pos,CampfireBlock.LIT,false);
        p.setItemInHand(hand,stack("fire_starter"));
        var hit=new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(abs.getX()+.5,abs.getY()+.5,abs.getZ()+.5),Direction.UP,abs,false);
        Camping.use(p,w,hand,hit);
        h.assertBlockProperty(pos,CampfireBlock.LIT,true);
        h.assertTrue(p.getMainHandItem().getDamageValue()==1,"starter wear");
        h.succeed();
    }
}
