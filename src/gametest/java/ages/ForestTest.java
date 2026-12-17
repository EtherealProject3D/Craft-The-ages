package ages;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

/** Exercise both the installed JAR and the development build through public game APIs. */
final class ForestTest {
    static final String[] TREES="birch oak spruce cherry poplar acacia dark_oak jungle pine redwood willow".split(" ");
    static final BlockPos START=new BlockPos(0,196,0);
    private static BlockPos root(int i){return START.offset((i%6)*11,0,-(i/6)*14);}
    private static Block block(String id){return Objects.requireNonNull(BuiltInRegistries.BLOCK.getValue(Identifier.parse(id)),id);}
    private static String id(BlockState s){return BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();}
    private static int value(BlockState state,String name){
        var property=state.getBlock().getStateDefinition().getProperty(name);
        if(property==null)throw new AssertionError(name+" in "+state);
        return (Integer)state.getValue(property);
    }
    static void survey(ServerLevel level,int x,int z){
        var counts=new TreeMap<String,Integer>();
        var pos=new BlockPos.MutableBlockPos();
        for(int u=x-55;u<x+55;u++)for(int v=z-55;v<z+55;v++){
            if(!level.hasChunkAt(pos.set(u,80,v)))continue;
            for(int y=level.getSeaLevel()-2;y<175;y++){
                var state=level.getBlockState(pos.set(u,y,v));
                if(state.is(BlockTags.LOGS)&&id(state).endsWith("_stem")&&value(state,"tree_age")>0)
                    counts.merge(id(state),1,Integer::sum);
            }
        }
        System.out.println("FOREST natural trees "+x+" "+z+" "+counts);
        if(counts.isEmpty())throw new AssertionError("No natural trees");
    }
    static void clearance(ServerLevel w,int x,int z){
        int sampled=0;
        var cursor=new BlockPos.MutableBlockPos();
        for(int i=x-72;i<=x+72;i++)for(int j=z-72;j<=z+72;j++){
            if(!w.hasChunkAt(cursor.set(i,80,j)))continue;
            for(int y=w.getSeaLevel()-2;y<w.getSeaLevel()+60;y++){
                var base=w.getBlockState(cursor.set(i,y,j));
                if(!base.is(Blocks.DIRT_PATH)&&!base.is(Blocks.SPRUCE_PLANKS)&&!base.is(Blocks.COBBLESTONE)
                        &&!base.is(Blocks.STONE_BRICKS)&&!base.is(Blocks.OAK_STAIRS))continue;
                sampled++;
                for(int h=1;h<=3;h++){
                    var above=w.getBlockState(cursor.set(i,y+h,j));
                    if(id(above).endsWith("_crown")||id(above).endsWith("_limb")||id(above).endsWith("_stem"))
                        throw new AssertionError("Tree over floor or road at "+cursor+" "+above);
                }
            }
        }
        if(sampled<100)throw new AssertionError("Missing town");
        System.out.println("FOREST floor and road clearance OK "+sampled);
    }
    private static void advance(ServerLevel w,BlockPos p){
        var state=w.getBlockState(p);
        ((BonemealableBlock)state.getBlock()).performBonemeal(w,w.getRandom(),p,state,BonemealSource.INTERACTION);
    }
    private static void naturalGrowth(ServerLevel level,BlockPos p){
        var state=level.getBlockState(p);
        int age=value(state,"tree_age");
        for(int n=0;n<500&&level.getBlockState(p)==state;n++)
            state.randomTick(level,p,level.getRandom());
        if(value(level.getBlockState(p),"tree_age")!=age+1)throw new AssertionError("Random growth "+p);
    }
    private static void products(ServerLevel w,BlockPos p,Block sapling){
        boolean foliage=false,branch=false;
        for(var pos:BlockPos.betweenClosed(p.offset(-3,1,-3),p.offset(3,20,3))){
            var part=w.getBlockState(pos);
            if(!foliage&&id(part).endsWith("_crown")){
                if(!part.is(BlockTags.LEAVES)||!part.getCollisionShape(w,pos).isEmpty())
                    throw new AssertionError("Foliage "+part);
                foliage=true;
            }
            if(!branch&&id(part).endsWith("_limb")){
                var drops=Block.getDrops(part,w,pos,null);
                if(drops.size()!=1||!drops.getFirst().is(Items.STICK))throw new AssertionError("Branch "+drops);
                branch=true;
            }
        }
        if(!foliage||!branch)throw new AssertionError("Missing foliage or branch "+sapling);
    }
    static void orchard(ClientGameTestContext client,TestServerContext test){
        test.runCommand("gamemode spectator @a");
        test.runCommand("gamerule minecraft:random_tick_speed 0");
        test.runCommand("time set noon");
        test.runCommand("tp @a 24 204 26 0 10");
        client.waitTicks(80);
        test.runOnServer(server->{
            var w=server.overworld();
            for(int i=0;i<TREES.length;i++){
                var p=root(i);
                for(var ground:BlockPos.betweenClosed(p.offset(-5,-1,-5),p.offset(5,-1,5)))
                    w.setBlock(ground,Blocks.GRASS_BLOCK.defaultBlockState(),2);
                var tree=block((i>=8?"crafttheages:":"minecraft:")+TREES[i]+"_sapling");
                w.setBlockAndUpdate(p,tree.defaultBlockState());
                var drops=Block.getDrops(w.getBlockState(p),w,p,null);
                if(drops.size()!=1||!drops.getFirst().is(tree.asItem()))throw new AssertionError("Sapling "+tree+" "+drops);
            }
        });
        client.waitTicks(10);
        for(int stage=1;stage<=3;stage++){
            int age=stage;
            test.runOnServer(server->{
                var w=server.overworld();
                for(int i=0;i<TREES.length;i++){
                    var p=root(i);
                    if(age==2){
                        var roof=p.above(4);
                        w.setBlockAndUpdate(roof,Blocks.GLASS.defaultBlockState());
                        advance(w,p);
                        if(value(w.getBlockState(p),"tree_age")!=1||!w.getBlockState(roof).is(Blocks.GLASS))
                            throw new AssertionError("Grew through roof "+TREES[i]);
                        w.setBlockAndUpdate(roof,Blocks.AIR.defaultBlockState());
                    }
                    if(i==0&&age>1)naturalGrowth(w,p);
                    else advance(w,p);
                    var state=w.getBlockState(p);
                    if(!id(state).equals(TREES[i]+"_stem")||value(state,"tree_age")!=age
                        ||value(state,"girth")<age||!state.is(BlockTags.LOGS))
                        throw new AssertionError("Stage "+age+" at "+p+" got "+state);
                    if(age==3){
                        products(w,p,block((i>=8?"crafttheages:":"minecraft:")+TREES[i]+"_sapling"));
                        String base=i==10?"oak":i>=8?"spruce":TREES[i];
                        var log=block("minecraft:"+base+"_log");
                        var drops=Block.getDrops(state,w,p,null);
                        if(drops.size()!=1||!drops.getFirst().is(log.asItem()))throw new AssertionError("Drops "+drops);
                        boolean soft=Set.of("birch","spruce","poplar").contains(base);
                        if(Camping.mayHarvest(state,new ItemStack(Items.STONE_AXE))||
                            Camping.mayHarvest(state,new ItemStack(Camping.flintHatchet))||
                            Camping.mayHarvest(state,new ItemStack(Items.COPPER_AXE))!=(soft&&value(state,"girth")<4)||
                            Camping.mayHarvest(state,new ItemStack(Ages.item("bronze_axe")))!=(value(state,"girth")<4)||
                            !Camping.mayHarvest(state,new ItemStack(Items.IRON_AXE)))throw new AssertionError("Tools "+base);
                    }
                }
                System.out.println("FOREST orchard stage "+age+" OK");
            });
            client.waitTicks(10);
        }
        test.runOnServer(server->{
            var w=server.overworld();
            var p=root(11);
            w.setBlockAndUpdate(p.below(),Blocks.DIRT.defaultBlockState());
            w.setBlockAndUpdate(p,Blocks.OAK_SAPLING.defaultBlockState());
            advance(w,p);
            advance(w,p);
            if(value(w.getBlockState(p),"tree_age")!=2)throw new AssertionError("Medium oak");
        });
        test.runCommand("tp @a 16 200 21 180 -4");
        client.getInput().pressKey(InputConstants.KEY_F1);
        client.waitTicks(25);
        client.takeScreenshot("woodland");
        test.runCommand("tp @a 4 197 6 145 -22");
        client.waitTicks(20);
        client.takeScreenshot("birch");
        client.getInput().pressKey(InputConstants.KEY_F1);
        harvest(client,test);
    }
    private static int items(ServerLevel level,BlockPos center,Item item){
        return level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
            new net.minecraft.world.phys.AABB(center).inflate(10)).stream()
            .map(net.minecraft.world.entity.item.ItemEntity::getItem).filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();
    }
    static void harvest(ClientGameTestContext c,TestServerContext test){
        var root=root(0);
        test.runCommand("tp @a 7 196 4 90 -15");
        test.runCommand("gamemode survival @a");
        c.waitTicks(5);
        c.getInput().pressKey(InputConstants.KEY_F1);
        test.runOnServer(server->{
            var w=server.overworld();
            var p=w.players().getFirst();
            var base=w.getBlockState(root);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Camping.flintHatchet));
            p.gameMode.destroyBlock(root);
            if(w.getBlockState(root)!=base)throw new AssertionError("Flint felled birch");
            BlockPos twig=null;
            for(var q:BlockPos.betweenClosed(root.offset(-1,1,-1),root.offset(1,8,1))){
                if(id(w.getBlockState(q)).equals("birch_limb")){twig=q.immutable();break;}
            }
            if(twig==null)throw new AssertionError("No twig");
            var original=w.getBlockState(twig);
            p.gameMode.destroyBlock(twig);
            if(!w.isEmptyBlock(twig)||items(w,root,Camping.cutBranch)!=1||!w.getBlockTicks().hasScheduledTick(root,base.getBlock()))
                throw new AssertionError("Prune "+w.getBlockState(twig)+" branches "+items(w,root,Camping.cutBranch));
            w.setBlockAndUpdate(twig,Blocks.GLASS.defaultBlockState());
            base.tick(w,root,w.getRandom());
            if(!w.getBlockState(twig).is(Blocks.GLASS))throw new AssertionError("Replaced glass");
            w.removeBlock(twig,false);
            base.tick(w,root,w.getRandom());
            if(w.getBlockState(twig)!=original)throw new AssertionError("Did not regrow");
            var oak=root(1);
            boolean tested=false;
            for(var q:BlockPos.betweenClosed(oak.offset(-1,1,-1),oak.offset(1,8,1))){
                var bough=w.getBlockState(q);
                if(id(bough).equals("oak_limb")&&value(bough,"part")==1){
                    p.gameMode.destroyBlock(q.immutable());
                    if(w.getBlockState(q)!=bough)throw new AssertionError("Pruned a heavy bough");
                    tested=true;
                    break;
                }
            }
            if(!tested)throw new AssertionError("Missing heavy oak bough");
            System.out.println("TIMBER flint, thick bough, prune and regrowth OK");
            for(var soil:BlockPos.betweenClosed(root.offset(-2,-1,0),root.offset(10,-1,13)))
                w.setBlock(soil,Blocks.GRASS_BLOCK.defaultBlockState(),2);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.COPPER_AXE));
            p.setYRot(0);
            w.setBlockAndUpdate(root.south(),Blocks.STONE.defaultBlockState());
            p.gameMode.destroyBlock(root);
            if(w.getBlockState(root)!=base||p.getMainHandItem().getDamageValue()!=0)throw new AssertionError("Fell into wall");
            w.removeBlock(root.south(),false);
            var observer=net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(w,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            observer.snapTo(root.getX()+.5,root.getY(),root.getZ()+2.5);
            w.addFreshEntity(observer);
            p.gameMode.destroyBlock(root);
            if(w.getBlockState(root)!=base||p.getMainHandItem().getDamageValue()!=0)throw new AssertionError("Occupied landing");
            observer.discard();
            var rule=Camping.protectedSite;
            try{
                Camping.protectedSite=(player,pos)->pos.equals(root.south(3));
                p.gameMode.destroyBlock(root);
                if(w.getBlockState(root)!=base||p.getMainHandItem().getDamageValue()!=0)throw new AssertionError("Fell onto protected land");
            }finally{Camping.protectedSite=rule;}
            p.gameMode.destroyBlock(root.above());
            if(!id(w.getBlockState(root.above())).equals("birch_stem"))throw new AssertionError("Floating trunk");
            w.setBlockAndUpdate(root.south(4),Blocks.COBBLESTONE.defaultBlockState());
            p.gameMode.destroyBlock(root);
            if(!id(w.getBlockState(root)).equals("birch_timber")||!w.getBlockState(root.south(4)).is(Blocks.COBBLESTONE)
                    ||value(w.getBlockState(root.south(4).above()),"rot")!=0||p.getMainHandItem().getDamageValue()!=1
                    ||items(w,root,Items.BIRCH_LOG)!=0)throw new AssertionError("Landing "+w.getBlockState(root));
            System.out.println("TIMBER blocked lane, plot guard, obstacle, stump and single wear OK");
        });
        c.waitTicks(17);
        c.takeScreenshot("falling");
        c.waitTicks(20);
        test.runCommand("gamemode spectator @a");
        test.runCommand("tp @a 6 198 7 114 21");
        c.waitTicks(8);
        c.takeScreenshot("landed");
        test.runOnServer(server->{
            var w=server.overworld();
            var log=root.south(4).above();
            if(value(w.getBlockState(log),"rot")!=1)throw new AssertionError("No impact");
            for(var q:List.of(root,log,root.south(2).above())){
                for(int n=0;n<2;n++)w.getBlockState(q).tick(w,q,w.getRandom());
                if(value(w.getBlockState(q),"rot")!=3)throw new AssertionError("Mushrooms");
            }
        });
        c.waitTicks(10);
        c.takeScreenshot("decay");
        c.getInput().pressKey(InputConstants.KEY_F1);
        test.runCommand("tp @a 5 196 3 90 0");
        test.runCommand("gamemode survival @a");
        test.runOnServer(server->{
            var w=server.overworld();
            var p=w.players().getFirst();
            var cut=root.south();
            p.gameMode.destroyBlock(cut);
            if(!w.isEmptyBlock(cut)||items(w,root,Items.BIRCH_LOG)!=1)throw new AssertionError("Section drop");
            for(var q:List.of(root,root.south(4).above())){
                w.getBlockState(q).tick(w,q,w.getRandom());
                if(!w.isEmptyBlock(q))throw new AssertionError("Decay");
            }
            if(items(w,root,Items.BIRCH_LOG)!=1)throw new AssertionError("Decay dropped a log");
            System.out.println("TIMBER section yield and rot OK");
        });
        test.runCommand("gamemode spectator @a");
        test.runCommand("tp @a 7 200 -14 90 0");
        test.runOnServer(server->{
            var w=server.overworld();
            var p=w.players().getFirst();
            woodshop(w,p);
            var oak=root(1);
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_AXE));
            p.setYRot(0);
            p.gameMode.destroyBlock(oak);
            if(!id(w.getBlockState(oak)).equals("oak_timber"))throw new AssertionError("Oak fell");
            p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        });
        test.runCommand("tp @a 10 198 -15 31 22");
        c.getInput().pressKey(InputConstants.KEY_F1);
        c.waitTicks(20);
        c.takeScreenshot("cabin-joint");
        c.getInput().pressKey(InputConstants.KEY_F1);
    }
    private static final BlockPos BENCH=START.offset(7,0,-12);
    private static void woodshop(ServerLevel w,net.minecraft.server.level.ServerPlayer p){
        var main=net.minecraft.world.InteractionHand.MAIN_HAND;
        var off=net.minecraft.world.InteractionHand.OFF_HAND;
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        w.setBlockAndUpdate(BENCH,block("crafttheages:chopping_block").defaultBlockState());
        p.getInventory().clearContent();
        p.getInventory().setSelectedSlot(0);
        p.setItemInHand(main,new ItemStack(Camping.cutBranch,2));
        var flint=new ItemStack(Camping.flintHatchet);
        p.setItemInHand(off,flint);
        TradeTest.use(p,BENCH);
        if(flint.getDamageValue()!=1||p.getMainHandItem().getCount()!=1||TradeTest.count(p,Items.OAK_PLANKS)!=3)
            throw new AssertionError("Branch chopping");
        p.setItemInHand(main,new ItemStack(Items.OAK_LOG));
        TradeTest.use(p,BENCH);
        if(!p.getMainHandItem().is(Items.OAK_LOG)||flint.getDamageValue()!=1)throw new AssertionError("Flint log");
        var copper=new ItemStack(Items.COPPER_AXE);
        p.setItemInHand(off,copper);
        TradeTest.use(p,BENCH);
        if(copper.getDamageValue()!=0)throw new AssertionError("Hardwood");
        p.setItemInHand(main,new ItemStack(Items.BIRCH_LOG));
        TradeTest.use(p,BENCH);
        if(copper.getDamageValue()!=1||TradeTest.count(p,Items.BIRCH_PLANKS)!=6)throw new AssertionError("Softwood");
        for(String wood:"oak spruce birch poplar acacia jungle dark_oak pale_oak mangrove cherry".split(" ")){
            p.getInventory().clearContent();
            var axe=new ItemStack(Items.IRON_AXE);
            var log=block("minecraft:"+wood+"_log");
            var round=block("crafttheages:"+wood+"_round_log");
            p.setItemInHand(main,new ItemStack(log.asItem()));
            p.setItemInHand(off,axe);
            p.setShiftKeyDown(true);
            TradeTest.use(p,BENCH);
            if(!p.getMainHandItem().is(round.asItem())||axe.getDamageValue()!=1)throw new AssertionError("Shape "+wood);
            var state=round.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.X);
            var drops=Block.getDrops(state,w,BENCH,null);
            if(!state.is(BlockTags.LOGS)||drops.size()!=1||!drops.getFirst().is(round.asItem())||
                Camping.mayHarvest(state,flint)||!Camping.mayHarvest(state,axe))throw new AssertionError("Cabin "+wood);
            w.setBlockAndUpdate(BENCH.above(),state);
            TradeTest.use(p,BENCH);
            p.setShiftKeyDown(false);
            if(!p.getMainHandItem().is(log.asItem())||axe.getDamageValue()!=2)throw new AssertionError("Unshape "+wood);
        }
        // A cabin corner makes the three end-grain axes visible in one frame.
        var beam=block("crafttheages:spruce_round_log").defaultBlockState();
        var corner=BENCH.offset(-2,0,4);
        // Join the two rows of orchard plots and put a floor under the display.
        for(var at:BlockPos.betweenClosed(corner.offset(-12,-1,0),corner.offset(12,-1,2)))
            w.setBlock(at,Blocks.GRASS_BLOCK.defaultBlockState(),2);
        for(var at:BlockPos.betweenClosed(corner.below(),corner.offset(4,-1,-4)))
            w.setBlock(at,Blocks.OAK_PLANKS.defaultBlockState(),2);
        for(int y=0;y<3;y++){
            for(int i=1;i<=3;i++){
                w.setBlockAndUpdate(corner.above(y).east(i),beam.setValue(RotatedPillarBlock.AXIS,Direction.Axis.X));
                w.setBlockAndUpdate(corner.above(y).north(i),beam.setValue(RotatedPillarBlock.AXIS,Direction.Axis.Z));
            }
            for(var post:List.of(corner,corner.east(4),corner.north(4)))
                w.setBlockAndUpdate(post.above(y),block("crafttheages:oak_round_log").defaultBlockState());
        }
        System.out.println("WOODSHOP branch, wear, tiers, six planks, ten logs, drops and conversions OK");
    }
    static void reloaded(ClientGameTestContext c,TestServerContext test){
        c.waitTicks(45);
        test.runOnServer(server->{
            var level=server.overworld();
            var corner=BENCH.offset(-2,0,4);
            if(level.getBlockState(corner.above()).getValue(RotatedPillarBlock.AXIS)!=Direction.Axis.Y||
                level.getBlockState(corner.north().above()).getValue(RotatedPillarBlock.AXIS)!=Direction.Axis.Z)
                throw new AssertionError("Cabin corner reload");
            var cabin=level.getBlockState(BENCH.above());
            if(!id(cabin).equals("cherry_round_log")||cabin.getValue(RotatedPillarBlock.AXIS)!=Direction.Axis.X)
                throw new AssertionError("Horizontal round log reload");
            if(!id(level.getBlockState(root(1))).equals("oak_timber")||
                    value(level.getBlockState(root(1).south()),"rot")!=1||
                    !level.getBlockTicks().hasScheduledTick(root(1).south(),level.getBlockState(root(1).south()).getBlock())||
                    value(level.getBlockState(root(0).south(2).above()),"rot")!=3)
                throw new AssertionError("Felled timber reload");
            for(int i=2;i<TREES.length;i++){
                var state=level.getBlockState(root(i));
                if(!id(state).equals(TREES[i]+"_stem")||value(state,"tree_age")!=3)
                    throw new AssertionError("Lost tree "+TREES[i]);
            }
            var p=root(11);
            if(value(level.getBlockState(p),"tree_age")!=2)throw new AssertionError("Reloaded medium oak");
            naturalGrowth(level,p);
            System.out.println("FOREST timber, standing trees and oak growth reloaded OK");
        });
    }
}
